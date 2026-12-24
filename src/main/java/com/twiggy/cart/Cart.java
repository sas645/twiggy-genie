package com.twiggy.cart;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.SortedMap;
import java.util.TreeMap;
import org.hibernate.annotations.SortNatural;

/** One person's cart: dish ids and how many of each. Prices aren't stored, so the cart always shows today's. */
@Entity
@Table(name = "carts")
class Cart {

    @Id
    private Long userId;
    private String restaurantId;        // empty while the cart is empty
    private Instant updatedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cart_items", joinColumns = @JoinColumn(name = "user_id"))
    @MapKeyColumn(name = "dish_id")
    @Column(name = "quantity")
    @SortNatural
    private SortedMap<String, Integer> items = new TreeMap<>();

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Cart() {}

    Cart(Long userId, Instant now) {
        this.userId = userId;
        this.updatedAt = now;
    }

    /** Sets how many of a dish are in the cart. Zero takes the dish out. */
    void set(String restaurantId, String dishId, int quantity, Instant now) {
        if (quantity == 0) {
            items.remove(dishId);
        } else {
            items.put(dishId, quantity);
        }
        this.restaurantId = items.isEmpty() ? null : restaurantId;
        updatedAt = now;
    }

    void clear(Instant now) {
        items.clear();
        restaurantId = null;
        updatedAt = now;
    }

    String restaurantId() { return restaurantId; }

    SortedMap<String, Integer> items() { return items; }

    int quantityOf(String dishId) { return items.getOrDefault(dishId, 0); }
}
