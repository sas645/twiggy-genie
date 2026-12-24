package com.twiggy.cart;

import com.twiggy.catalog.Dish;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** One dish in a cart, a preview or an order. Money is in whole rupees. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CartLine(String dishId, String name, int unitPrice, int quantity, int lineTotal) {

    static CartLine of(Dish dish, int quantity) {
        return of(dish.id(), dish.name(), dish.price(), quantity);
    }

    public static CartLine of(String dishId, String name, int unitPrice, int quantity) {
        return new CartLine(dishId, name, unitPrice, quantity, unitPrice * quantity);
    }
}
