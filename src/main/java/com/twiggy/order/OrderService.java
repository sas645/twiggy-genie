package com.twiggy.order;

import com.twiggy.cart.CartService;
import com.twiggy.cart.PricedCart;
import com.twiggy.catalog.Catalog;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * From a full cart to a delivered order. No order without the user's yes to exactly this cart, and above ₹2,000 not
 * without a second yes. The checks run in the order of docs/DOMAIN_RULES.md, "Preview and place".
 */
@Service
public class OrderService {

    private static final Duration LIFETIME = Duration.ofMinutes(5);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ProfileService profiles;
    private final CartService carts;
    private final ConfirmationRepository confirmations;
    private final ReconfirmationTokenRepository reconfirmations;
    private final OrderRepository orders;
    private final Catalog catalog;
    private final DeliverySimulator simulator;
    private final Clock clock;

    OrderService(ProfileService profiles, CartService carts, ConfirmationRepository confirmations,
                 ReconfirmationTokenRepository reconfirmations, OrderRepository orders, Catalog catalog,
                 DeliverySimulator simulator, Clock clock) {
        this.profiles = profiles;
        this.carts = carts;
        this.confirmations = confirmations;
        this.reconfirmations = reconfirmations;
        this.orders = orders;
        this.catalog = catalog;
        this.simulator = simulator;
        this.clock = clock;
    }

    /** Checks the cart and makes a confirmation for it. Nothing is ordered yet. */
    @Transactional
    public Preview preview(Long userId) {
        Profile profile = profiles.lock(userId);
        PricedCart cart = carts.current(profile);
        carts.check(profile, cart);
        Instant now = clock.instant();
        String id = randomId("cnf_");
        confirmations.save(new Confirmation(id, userId, CartFingerprint.of(profile, cart), cart.total(), cart.needsSecondYes(),
                now, now.plus(LIFETIME)));
        return Preview.of(id, LIFETIME.toSeconds(), cart, profile);
    }

    /**
     * Turns one confirmation into one order. A refusal must not undo the transaction, because the first refusal of a big
     * order saves the token for the second yes. Nothing else is written before the last refusal.
     */
    @Transactional(noRollbackFor = Refusal.class)
    public OrderView place(Long userId, String confirmationId, String reconfirmationToken) {
        Profile profile = profiles.lock(userId);        // of two calls at the same moment, the second waits here
        Instant now = clock.instant();

        Confirmation confirmation = confirmations.findByIdAndUserId(confirmationId, userId).orElseThrow(() ->
                new Refusal(RefusalCode.CONFIRMATION_NOT_FOUND, "There is no preview with this confirmation_id."));
        if (confirmation.orderId() != null) {
            throw new Refusal(RefusalCode.CONFIRMATION_USED, "This confirmation was already used.",
                    Map.of("order_id", PlacedOrder.publicId(confirmation.orderId())));
        }
        if (now.isAfter(confirmation.expiresAt())) {
            throw new Refusal(RefusalCode.CONFIRMATION_EXPIRED, "This preview has expired.");
        }
        PricedCart cart = carts.current(profile);
        if (!CartFingerprint.of(profile, cart).equals(confirmation.cartHash())) {
            throw new Refusal(RefusalCode.CART_CHANGED, "The cart or the address isn't the one that the user said yes to.");
        }
        carts.check(profile, cart);
        if (confirmation.needsReconfirmation()) {
            checkSecondYes(confirmation, reconfirmationToken, now);
        }

        PlacedOrder order = orders.save(new PlacedOrder(profile, cart, confirmationId, now));
        if (confirmations.use(confirmationId, userId, order.id()) == 0) {
            // can't happen while the lock above works; if it ever does, this undoes the second order
            throw new IllegalStateException("A confirmation was used twice");
        }
        carts.clear(userId);
        return view(order);
    }

    /** Without an id: the latest order. */
    @Transactional(readOnly = true)
    public OrderView track(Long userId, String orderId) {
        return view(isMissing(orderId)
                ? orders.findFirstByUserIdOrderByIdDesc(userId).orElseThrow(() ->
                        new Refusal(RefusalCode.ORDER_NOT_FOUND, "There are no orders yet."))
                : find(userId, orderId));
    }

    /** The latest 20 orders, the newest first. */
    @Transactional(readOnly = true)
    public List<OrderView> list(Long userId) {
        return orders.findTop20ByUserIdOrderByIdDesc(userId).stream().map(this::view).toList();
    }

    @Transactional
    public OrderView cancel(Long userId, String orderId) {
        profiles.lock(userId);
        PlacedOrder order = find(userId, orderId);
        OrderStatus status = simulator.statusOf(order);
        if (status != OrderStatus.PLACED && status != OrderStatus.ACCEPTED) {
            throw new Refusal(RefusalCode.CANCEL_NOT_ALLOWED, "This order can't be cancelled: it is " + status + ".",
                    Map.of("status", status));
        }
        order.cancel(clock.instant());
        return view(order);
    }

    /** Only a refusal ever hands out the token. So a big order always takes two calls, with time to ask in between. */
    private void checkSecondYes(Confirmation confirmation, String token, Instant now) {
        if (isMissing(token)) {
            String fresh = randomId("rcf_");
            reconfirmations.save(new ReconfirmationToken(fresh, confirmation.id(), now.plus(LIFETIME)));
            throw new Refusal(RefusalCode.RECONFIRMATION_REQUIRED,
                    "Nothing is ordered yet: ₹" + confirmation.total() + " is above ₹" + PricedCart.HIGH_VALUE_LIMIT + ".",
                    Map.of("reconfirmation_token", fresh, "total", confirmation.total()));
        }
        reconfirmations.findById(token).filter(found -> found.worksFor(confirmation, now)).orElseThrow(() ->
                new Refusal(RefusalCode.RECONFIRMATION_INVALID, "This reconfirmation_token doesn't fit this order.")).use(now);
    }

    private PlacedOrder find(Long userId, String orderId) {
        return PlacedOrder.readPublicId(orderId).flatMap(id -> orders.findByIdAndUserId(id, userId)).orElseThrow(() ->
                new Refusal(RefusalCode.ORDER_NOT_FOUND, "There is no order " + orderId + "."));
    }

    private OrderView view(PlacedOrder order) {
        String restaurantName = catalog.restaurant(order.restaurantId()).orElseThrow().name();
        return new OrderView(PlacedOrder.publicId(order.id()), simulator.statusOf(order), order.restaurantId(), restaurantName,
                order.lines(), order.total(), order.etaMinutes(), simulator.minutesLeft(order), order.deliveryAddress(),
                order.placedAt().truncatedTo(ChronoUnit.SECONDS).toString());
    }

    /** Assistants sometimes send an empty text for an argument that they mean to leave out. */
    private static boolean isMissing(String argument) {
        return argument == null || argument.isBlank();
    }

    /** 128 random bits: nobody can guess one within five minutes, or ever. */
    private static String randomId(String prefix) {
        byte[] random = new byte[16];
        RANDOM.nextBytes(random);
        return prefix + HexFormat.of().formatHex(random);
    }
}
