package com.twiggy.order;

import com.twiggy.cart.CartLine;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** An order as the website and the AI assistants see it. minutes_remaining is 0 once it is delivered or cancelled.
 *  placed_at is text like 2026-12-26T15:54:00Z. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderView(String orderId, OrderStatus status, String restaurantId, String restaurantName, List<CartLine> items,
                        int total, int etaMinutes, int minutesRemaining, String deliveryAddress, String placedAt) {}
