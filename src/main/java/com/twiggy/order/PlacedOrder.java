package com.twiggy.order;

import com.twiggy.cart.CartLine;
import com.twiggy.cart.PricedCart;
import com.twiggy.profile.Profile;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

/** An order as it was placed. Names and prices are copies, so it stays right when a menu changes. */
@Entity
@Table(name = "orders")
class PlacedOrder {

    private static final Pattern PUBLIC_ID = Pattern.compile("ord_(\\d{1,18})");

    @Embeddable
    record Item(String dishId, String name, int unitPrice, int quantity) {}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String restaurantId;
    private int total;
    private String deliveryAddress;
    private int prepMinutes;
    private int travelMinutes;
    private int etaMinutes;
    private Instant placedAt;
    private Instant cancelledAt;        // empty for an order that wasn't cancelled
    private String confirmationId;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)         // a list of orders needs one more query for all their dishes, not one each
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    @OrderBy("dishId")
    private List<Item> items = new ArrayList<>();

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected PlacedOrder() {}

    PlacedOrder(Profile profile, PricedCart cart, String confirmationId, Instant now) {
        userId = profile.userId();
        restaurantId = cart.restaurant().id();
        total = cart.total();
        deliveryAddress = profile.address();        // the only way an address gets into an order
        prepMinutes = cart.prepMinutes();
        travelMinutes = cart.travelMinutes();
        etaMinutes = cart.etaMinutes();
        placedAt = now;
        this.confirmationId = confirmationId;
        cart.lines().forEach(line -> items.add(new Item(line.dishId(), line.name(), line.unitPrice(), line.quantity())));
    }

    /** The id that people and assistants see, like ord_7. */
    static String publicId(Long id) {
        return "ord_" + id;
    }

    static Optional<Long> readPublicId(String text) {
        Matcher parts = PUBLIC_ID.matcher(text);
        return parts.matches() ? Optional.of(Long.valueOf(parts.group(1))) : Optional.empty();
    }

    void cancel(Instant now) { cancelledAt = now; }

    boolean isCancelled() { return cancelledAt != null; }

    List<CartLine> lines() {
        return items.stream().map(item -> CartLine.of(item.dishId(), item.name(), item.unitPrice(), item.quantity())).toList();
    }

    Long id() { return id; }

    String restaurantId() { return restaurantId; }

    int total() { return total; }

    String deliveryAddress() { return deliveryAddress; }

    int prepMinutes() { return prepMinutes; }

    int travelMinutes() { return travelMinutes; }

    int etaMinutes() { return etaMinutes; }

    Instant placedAt() { return placedAt; }
}
