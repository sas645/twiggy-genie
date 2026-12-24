package com.twiggy.order;

import com.twiggy.cart.PricedCart;
import com.twiggy.common.Sha256;
import com.twiggy.profile.Profile;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

/** A short text that is different as soon as a dish, a number, a price, the restaurant or the address is different. */
final class CartFingerprint {

    static String of(Profile profile, PricedCart cart) {
        String items = cart.lines().stream()
                .map(line -> "[\"" + line.dishId() + "\"," + line.quantity() + "," + line.unitPrice() + "]")
                .collect(Collectors.joining(","));
        String restaurant = cart.isEmpty() ? "" : cart.restaurant().id();
        String address = JsonMapper.shared().writeValueAsString(profile.address());     // a person typed it: quotes need care
        return Sha256.hex("{\"address\":[" + profile.lat() + "," + profile.lng() + "," + address + "],\"items\":[" + items
                + "],\"restaurant_id\":\"" + restaurant + "\"}");
    }

    private CartFingerprint() {}
}
