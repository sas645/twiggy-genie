package com.twiggy.order;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A preview that the user can say yes to: one user, one exact cart, five minutes, one order. */
@Entity
@Table(name = "order_confirmations")
class Confirmation {

    @Id
    private String id;
    private Long userId;
    private String cartHash;
    private int total;
    private boolean needsReconfirmation;
    private Instant createdAt;
    private Instant expiresAt;
    private Long orderId;               // empty until the order is placed; filled only by ConfirmationRepository.use

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Confirmation() {}

    Confirmation(String id, Long userId, String cartHash, int total, boolean needsReconfirmation, Instant createdAt,
                 Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.cartHash = cartHash;
        this.total = total;
        this.needsReconfirmation = needsReconfirmation;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    String id() { return id; }

    String cartHash() { return cartHash; }

    int total() { return total; }

    boolean needsReconfirmation() { return needsReconfirmation; }

    Instant expiresAt() { return expiresAt; }

    Long orderId() { return orderId; }
}
