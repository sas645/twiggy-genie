package com.twiggy.cart;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** The cart over plain HTTP. Every answer is the whole cart, so the page never has to guess what changed. */
@RestController
@RequestMapping("/api/cart")
class CartController {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record NewItem(String dishId, Integer quantity) {}

    record NewQuantity(Integer quantity) {}

    private final CartService carts;

    CartController(CartService carts) {
        this.carts = carts;
    }

    @GetMapping
    CartView view(@AuthenticationPrincipal Long userId) {
        return carts.view(userId);
    }

    @DeleteMapping
    CartView clear(@AuthenticationPrincipal Long userId) {
        return carts.clear(userId);
    }

    @PostMapping("/items")
    CartView add(@AuthenticationPrincipal Long userId, @RequestBody NewItem item) {
        return carts.add(userId, item.dishId(), item.quantity());
    }

    @PatchMapping("/items/{dishId}")
    CartView update(@AuthenticationPrincipal Long userId, @PathVariable String dishId, @RequestBody NewQuantity wanted) {
        return carts.update(userId, dishId, wanted.quantity());
    }
}
