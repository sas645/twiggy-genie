package com.twiggy.group;

import com.twiggy.account.AccountService;
import com.twiggy.cart.CartLine;
import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import com.twiggy.cart.OrderRules;
import com.twiggy.catalog.Catalog;
import com.twiggy.catalog.Dish;
import com.twiggy.catalog.DishSafety;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.group.GroupOrder.Wish;
import com.twiggy.group.GroupView.Status;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileService;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ordering together. A friend's dish goes into the host's cart through the same CartService as every other dish, so no rule
 * is skipped, and it must fit the friend's own rules as well. A friend can never order: that stays the host's yes, and a
 * dish added after the preview makes that preview invalid (CART_CHANGED).
 */
@Service
public class GroupService {

    private static final int MOST_FOR_ONE_FRIEND = 20;
    private static final int LONGEST_NAME = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GroupOrderRepository groups;
    private final CartService carts;
    private final ProfileService profiles;
    private final AccountService accounts;
    private final Catalog catalog;
    private final Clock clock;

    GroupService(GroupOrderRepository groups, CartService carts, ProfileService profiles, AccountService accounts,
                 Catalog catalog, Clock clock) {
        this.groups = groups;
        this.carts = carts;
        this.profiles = profiles;
        this.accounts = accounts;
        this.catalog = catalog;
        this.clock = clock;
    }

    /** Makes the link for the restaurant of the cart, or gives the one that is already open. */
    @Transactional
    GroupView open(Long hostId) {
        profiles.lock(hostId);
        String restaurantId = carts.view(hostId).restaurantId();
        if (restaurantId == null) {
            throw new Refusal(RefusalCode.CART_EMPTY, "Put your own dish on the plate first, so your friends know the restaurant.");
        }
        GroupOrder group = findOpen(hostId).orElse(null);
        if (group != null && !group.restaurantId().equals(restaurantId)) {
            group.close(clock.instant());
            group = null;
        }
        return view(group != null ? group : groups.save(new GroupOrder(newCode(), hostId, restaurantId, clock.instant())), hostId);
    }

    /** The host's open link, or nothing. */
    @Transactional(readOnly = true)
    Optional<GroupView> mine(Long hostId) {
        return findOpen(hostId).map(group -> view(group, hostId));
    }

    /** What friends have added so far, dish id to quantity. Genie compares it before and after an answer. */
    @Transactional(readOnly = true)
    public Map<String, Integer> fromFriends(Long hostId) {
        return findOpen(hostId).map(GroupOrder::wishedFor).orElse(Map.of());
    }

    /** From now on nobody can add anything with the link. What is in the cart stays. */
    @Transactional
    void close(Long hostId) {
        profiles.lock(hostId);
        findOpen(hostId).ifPresent(group -> group.close(clock.instant()));
    }

    @Transactional(readOnly = true)
    GroupView view(String code, Long userId) {
        return view(groups.findById(code).orElseThrow(GroupService::notFound), userId);
    }

    /** Sets how many of a dish this person wants. Zero takes only this person's part out of the cart. */
    @Transactional
    GroupView want(String code, Long userId, String person, String dishId, Integer quantity) {
        Long hostId = groups.hostOf(code).orElseThrow(GroupService::notFound);
        Profile host = profiles.lock(hostId);       // two friends at the same moment: one after the other
        GroupOrder group = groups.findById(code).orElseThrow(GroupService::notFound);
        if (statusOf(group) != Status.OPEN) {
            throw new Refusal(RefusalCode.GROUP_CLOSED, "This group order is closed.");
        }
        if (quantity == null || quantity < 0 || quantity > MOST_FOR_ONE_FRIEND) {
            throw new Refusal(RefusalCode.INVALID_QUANTITY, "Pick 0 to " + MOST_FOR_ONE_FRIEND + " of a dish.");
        }
        Dish dish = catalog.dish(dishId).filter(found -> found.restaurantId().equals(group.restaurantId()))
                .orElseThrow(() -> new Refusal(RefusalCode.DISH_NOT_FOUND, "This restaurant has no dish " + dishId + "."));

        int inCart = quantityInCart(carts.view(hostId), dishId);
        int had = partOf(userId, group.split(dishId, inCart, ""));
        int more = quantity - had;
        if (more > 0) {
            OrderRules.checkFood(profiles.of(userId), dish);
            if (!DishSafety.conflicts(host, dish).isEmpty()) {     // don't tell a friend what the host is allergic to
                throw new Refusal(RefusalCode.HOST_CANT_ORDER, dish.name() + " doesn't fit the food rules of the person who orders.");
            }
            carts.add(hostId, dishId, more);
        } else if (more < 0) {
            carts.update(hostId, dishId, inCart + more);
        }
        if (!userId.equals(hostId)) {
            group.set(userId, nameOf(userId, person), dishId, quantity);
        }
        groups.saveAndFlush(group);
        groups.forgetUndo(hostId);
        return view(group, userId);
    }

    private GroupView view(GroupOrder group, Long userId) {
        String restaurant = catalog.restaurant(group.restaurantId()).orElseThrow().name();
        String host = accounts.nameOf(group.hostId()).split(" ")[0];
        boolean isHost = userId.equals(group.hostId());
        Status status = statusOf(group);
        if (status != Status.OPEN) {        // what the host does after that is their own business
            return new GroupView(group.code(), status, host, isHost, restaurant, group.closesAt(), List.of(), 0, List.of());
        }
        CartView cart = carts.view(group.hostId());
        List<CartLine> inCart = group.restaurantId().equals(cart.restaurantId()) ? cart.items() : List.of();
        List<GroupView.Line> lines = inCart.stream().map(line -> new GroupView.Line(line.dishId(), line.name(), line.quantity(),
                line.lineTotal(), group.split(line.dishId(), line.quantity(), host).stream()
                        .map(wish -> new GroupView.Part(wish.person(), wish.quantity(), wish.userId().equals(userId))).toList()))
                .toList();

        Profile reader = profiles.of(userId);
        Profile hostProfile = profiles.of(group.hostId());
        List<GroupView.Choice> menu = catalog.menu(group.restaurantId()).stream().map(dish -> new GroupView.Choice(dish.id(),
                dish.name(), dish.price(), dish.vegType(), dish.rating(),
                partOf(userId, group.split(dish.id(), quantityInCart(cart, dish.id()), host)),
                DishSafety.conflicts(reader, dish), DishSafety.conflicts(hostProfile, dish).isEmpty())).toList();
        return new GroupView(group.code(), status, host, isHost, restaurant, group.closesAt(), lines,
                lines.stream().mapToInt(GroupView.Line::lineTotal).sum(), menu);
    }

    private Optional<GroupOrder> findOpen(Long hostId) {
        return groups.findFirstByHostIdOrderByClosesAtDesc(hostId).filter(group -> statusOf(group) == Status.OPEN);
    }

    private Status statusOf(GroupOrder group) {
        if (groups.hasOrderedSince(group.hostId(), group.createdAt())) {
            return Status.ORDERED;
        }
        return group.isOver(clock.instant()) ? Status.CLOSED : Status.OPEN;
    }

    private String nameOf(Long userId, String person) {
        if (person == null || person.isBlank()) {
            return accounts.nameOf(userId);
        }
        if (person.strip().length() > LONGEST_NAME) {
            throw new Refusal(RefusalCode.INVALID_NAME, "This name is too long.");
        }
        return person.strip();
    }

    private static int quantityInCart(CartView cart, String dishId) {
        return cart.items().stream().filter(line -> line.dishId().equals(dishId)).mapToInt(CartLine::quantity).sum();
    }

    private static int partOf(Long userId, List<Wish> parts) {
        return parts.stream().filter(part -> part.userId().equals(userId)).mapToInt(Wish::quantity).sum();
    }

    /** 128 random bits: nobody can guess someone else's link. */
    private static String newCode() {
        byte[] random = new byte[16];
        RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private static Refusal notFound() {
        return new Refusal(RefusalCode.GROUP_NOT_FOUND, "There is no group order behind this link.");
    }
}
