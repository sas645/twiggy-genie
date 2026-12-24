package com.twiggy.cart;

import com.twiggy.catalog.Catalog;
import com.twiggy.catalog.Dish;
import com.twiggy.catalog.Eta;
import com.twiggy.catalog.Restaurant;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The cart. The website, AI assistants and Genie all change it here, so all of them meet the same rules. */
@Service
public class CartService {

    private static final int MOST_OF_ONE_DISH = 50;

    private final CartRepository carts;
    private final ProfileService profiles;
    private final Catalog catalog;
    private final Clock clock;

    CartService(CartRepository carts, ProfileService profiles, Catalog catalog, Clock clock) {
        this.carts = carts;
        this.profiles = profiles;
        this.catalog = catalog;
        this.clock = clock;
    }

    /** The checks run in the order of docs/DOMAIN_RULES.md, and the first one that fails is the answer. */
    @Transactional
    public CartView add(Long userId, String dishId, Integer howMany) {
        Profile profile = profiles.lock(userId);
        Dish dish = catalog.dish(dishId).orElseThrow(() ->
                new Refusal(RefusalCode.DISH_NOT_FOUND, "There is no dish " + dishId + "."));
        int quantity = howMany == null ? 1 : howMany;
        if (quantity < 1 || quantity > MOST_OF_ONE_DISH) {
            throw new Refusal(RefusalCode.INVALID_QUANTITY, "The quantity can't be " + quantity + ".");
        }
        Restaurant restaurant = restaurantOf(dish.restaurantId());
        OrderRules.check(profile, restaurant, dish);

        Cart cart = cartOf(userId);
        if (cart.restaurantId() != null && !cart.restaurantId().equals(restaurant.id())) {
            throw new Refusal(RefusalCode.CART_HAS_OTHER_RESTAURANT,
                    "The cart already has dishes from " + restaurantOf(cart.restaurantId()).name() + ".",
                    Map.of("restaurant_id", cart.restaurantId()));
        }
        int together = cart.quantityOf(dishId) + quantity;
        if (together > MOST_OF_ONE_DISH) {
            throw new Refusal(RefusalCode.INVALID_QUANTITY, "That would make " + together + " of one dish.");
        }
        cart.set(restaurant.id(), dishId, together, clock.instant());
        return CartView.of(price(profile, cart), profile);
    }

    /** Sets the number of a dish that is already in the cart. Zero takes it out. */
    @Transactional
    public CartView update(Long userId, String dishId, Integer quantity) {
        Profile profile = profiles.lock(userId);
        Cart cart = cartOf(userId);
        if (cart.quantityOf(dishId) == 0) {
            throw new Refusal(RefusalCode.NOT_IN_CART, "Dish " + dishId + " isn't in the cart.");
        }
        if (quantity == null || quantity < 0 || quantity > MOST_OF_ONE_DISH) {
            throw new Refusal(RefusalCode.INVALID_QUANTITY, "The quantity can't be " + quantity + ".");
        }
        cart.set(cart.restaurantId(), dishId, quantity, clock.instant());
        return CartView.of(price(profile, cart), profile);
    }

    @Transactional
    public CartView clear(Long userId) {
        Profile profile = profiles.lock(userId);
        cartOf(userId).clear(clock.instant());
        return CartView.of(PricedCart.EMPTY, profile);
    }

    @Transactional(readOnly = true)
    public CartView view(Long userId) {
        Profile profile = profiles.of(userId);
        return CartView.of(current(profile), profile);
    }

    /** The cart with today's prices, for a preview or an order. */
    public PricedCart current(Profile profile) {
        return carts.findById(profile.userId()).map(cart -> price(profile, cart)).orElse(PricedCart.EMPTY);
    }

    /** Asks the rules again about every dish: since it was added, the restaurant or the profile may have changed. */
    public void check(Profile profile, PricedCart cart) {
        if (cart.isEmpty()) {
            throw new Refusal(RefusalCode.CART_EMPTY, "The cart is empty.");
        }
        cart.lines().forEach(line -> OrderRules.check(profile, cart.restaurant(), dishOf(line.dishId())));
    }

    private PricedCart price(Profile profile, Cart cart) {
        if (cart.items().isEmpty()) {
            return PricedCart.EMPTY;
        }
        Restaurant restaurant = restaurantOf(cart.restaurantId());
        List<CartLine> lines = cart.items().entrySet().stream()
                .map(item -> CartLine.of(dishOf(item.getKey()), item.getValue()))
                .toList();
        int total = lines.stream().mapToInt(CartLine::lineTotal).sum();
        int prep = cart.items().keySet().stream().mapToInt(dishId -> dishOf(dishId).prepMinutes()).max().orElseThrow();
        double distance = Eta.distanceKm(profile.lat(), profile.lng(), restaurant.lat(), restaurant.lng());
        return new PricedCart(restaurant, lines, total, prep, Eta.travelMinutes(distance));
    }

    /** The first change creates the cart. The lock on the profile keeps two first changes apart. */
    private Cart cartOf(Long userId) {
        return carts.findById(userId).orElseGet(() -> carts.save(new Cart(userId, clock.instant())));
    }

    private Dish dishOf(String dishId) {
        return catalog.dish(dishId).orElseThrow();
    }

    private Restaurant restaurantOf(String restaurantId) {
        return catalog.restaurant(restaurantId).orElseThrow();
    }
}
