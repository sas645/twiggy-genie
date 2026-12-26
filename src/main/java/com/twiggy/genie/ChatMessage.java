package com.twiggy.genie;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** One line of a chat. A line with a model name used up some of the free AI quota; fixed sentences have none. */
@Entity
@Table(name = "chat_messages")
class ChatMessage {

    enum Role { user, assistant }

    private static final String ORDER = "ord_";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long conversationId;
    @Enumerated(EnumType.STRING)
    private Role role;
    private String content;
    private String model;
    private Integer tokensIn;
    private Integer tokensOut;
    private Instant createdAt;
    private Long orderId;       // the order that this line placed, mostly empty

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected ChatMessage() {}

    ChatMessage(Long conversationId, Role role, String content, Gemini.Usage usage, Instant now) {
        this.conversationId = conversationId;
        this.role = role;
        this.content = content;
        this.model = usage.model();
        this.tokensIn = usage.tokensIn();
        this.tokensOut = usage.tokensOut();
        this.createdAt = now;
    }

    /** The order's public id, like ord_7, belongs to this line from now on. */
    void placed(String publicOrderId) { orderId = Long.valueOf(publicOrderId.substring(ORDER.length())); }

    /** Null when this line placed no order. */
    @Nullable String orderId() { return orderId == null ? null : ORDER + orderId; }

    Long conversationId() { return conversationId; }

    Role role() { return role; }

    String content() { return content; }

    Instant createdAt() { return createdAt; }
}
