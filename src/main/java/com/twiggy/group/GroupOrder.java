package com.twiggy.group;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** One shared link. Friends who have it may add dishes of this restaurant to the host's cart, for two hours. */
@Entity
@Table(name = "group_orders")
class GroupOrder {

    private static final Duration OPEN_FOR = Duration.ofHours(2);

    /** This many of one dish are for this person. */
    @Embeddable
    record Wish(Long userId, String person, String dishId, int quantity) {}

    @Id
    private String code;
    private Long hostId;
    private String restaurantId;
    private Instant createdAt;
    private Instant closesAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "group_wishes", joinColumns = @JoinColumn(name = "code"))
    @OrderBy("userId, dishId")
    private List<Wish> wishes = new ArrayList<>();

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected GroupOrder() {}

    GroupOrder(String code, Long hostId, String restaurantId, Instant now) {
        this.code = code;
        this.hostId = hostId;
        this.restaurantId = restaurantId;
        this.createdAt = now.truncatedTo(ChronoUnit.SECONDS);
        this.closesAt = createdAt.plus(OPEN_FOR);
    }

    void set(Long userId, String person, String dishId, int quantity) {
        wishes.removeIf(wish -> wish.userId().equals(userId) && wish.dishId().equals(dishId));
        if (quantity > 0) {
            wishes.add(new Wish(userId, person, dishId, quantity));
        }
    }

    /**
     * Who gets how many of a dish, when the cart holds this many. The host may have taken some off, so never more than the
     * cart has. What nobody asked for is the host's own.
     */
    List<Wish> split(String dishId, int inCart, String hostName) {
        List<Wish> parts = new ArrayList<>();
        int left = inCart;
        for (Wish wish : wishes) {
            int part = wish.dishId().equals(dishId) ? Math.min(wish.quantity(), left) : 0;
            if (part > 0) {
                parts.add(new Wish(wish.userId(), wish.person(), dishId, part));
                left -= part;
            }
        }
        if (left > 0) {
            parts.addFirst(new Wish(hostId, hostName, dishId, left));
        }
        return parts;
    }

    Map<String, Integer> wishedFor() {
        return wishes.stream().collect(Collectors.toMap(Wish::dishId, Wish::quantity, Integer::sum));
    }

    void close(Instant now) { closesAt = now; }

    boolean isOver(Instant now) { return !now.isBefore(closesAt); }

    String code() { return code; }

    Long hostId() { return hostId; }

    String restaurantId() { return restaurantId; }

    Instant createdAt() { return createdAt; }

    Instant closesAt() { return closesAt; }
}
