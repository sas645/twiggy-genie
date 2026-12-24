package com.twiggy.order;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Proves that place_order was refused once already, so the user could be asked a second time. */
@Entity
@Table(name = "reconfirmation_tokens")
class ReconfirmationToken {

    @Id
    private String token;
    private String confirmationId;
    private Instant expiresAt;
    private Instant usedAt;             // empty until it was used

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected ReconfirmationToken() {}

    ReconfirmationToken(String token, String confirmationId, Instant expiresAt) {
        this.token = token;
        this.confirmationId = confirmationId;
        this.expiresAt = expiresAt;
    }

    boolean worksFor(Confirmation confirmation, Instant now) {
        return confirmationId.equals(confirmation.id()) && usedAt == null && !now.isAfter(expiresAt);
    }

    void use(Instant now) { usedAt = now; }
}
