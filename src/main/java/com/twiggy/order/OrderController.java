package com.twiggy.order;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Orders over plain HTTP. No address in any request: it always comes from the profile. */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Yes(String confirmationId, String reconfirmationToken) {}

    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/preview")
    Preview preview(@AuthenticationPrincipal Long userId) {
        return orders.preview(userId);
    }

    @PostMapping
    OrderView place(@AuthenticationPrincipal Long userId, @RequestBody Yes yes) {
        return orders.place(userId, yes.confirmationId(), yes.reconfirmationToken());
    }

    @GetMapping
    List<OrderView> list(@AuthenticationPrincipal Long userId) {
        return orders.list(userId);
    }

    @GetMapping("/{orderId}")
    OrderView track(@AuthenticationPrincipal Long userId, @PathVariable String orderId) {
        return orders.track(userId, orderId);
    }

    @PostMapping("/{orderId}/cancel")
    OrderView cancel(@AuthenticationPrincipal Long userId, @PathVariable String orderId) {
        return orders.cancel(userId, orderId);
    }
}
