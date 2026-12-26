package com.twiggy.common;

/**
 * Every reason Twiggy can say no. Programs rely on the code, so it never changes. The hint tells the reader, often an AI
 * assistant, what to do next. The number is the HTTP status that the REST API answers with.
 */
public enum RefusalCode {

    // the request itself is wrong
    INVALID_REQUEST(400, "Send numbers as 300 and yes or no as true or false."),
    INVALID_LANGUAGE(400, "Use english or hinglish."),
    INVALID_DIET(400, "Use veg, jain, eggetarian or nonveg."),
    UNSUPPORTED_CITY(400, "Use Bengaluru, Chennai, Delhi, Hyderabad, Mumbai or Pune."),
    INVALID_BUDGET(400, "The budget is a whole number of rupees, 1 or more."),
    INVALID_ALLERGENS(400, "Send at most 30 words."),
    INVALID_ADDRESS(400, "Use at most 300 characters."),
    INVALID_NAME(400, "Use 1 to 60 characters."),
    INVALID_EMAIL(400, "Use an address like asha@example.com."),
    INVALID_PASSWORD(400, "Use 8 to 72 characters."),
    INVALID_PEOPLE(400, "Plan for 1 to 50 people, with at most one entry in for_one for each of them."),
    INVALID_QUANTITY(400, "Use a whole number from 1 to 50. update_cart_item also takes 0, which removes the dish."),

    INVALID_MESSAGE(400, "Send a message of at most 500 characters, or an action with its dish_id, quantity or confirmation_id."),

    // who is calling
    NOT_SIGNED_IN(401, "Send the header Authorization: Bearer <token>. POST /api/eval/token gives a test token."),
    WRONG_LOGIN(401, "Check both and try again."),
    EMAIL_TAKEN(409, "Log in instead, or use another email."),
    TEST_USERS_ONLY(403, "Use a token from POST /api/eval/token."),
    TOO_MANY_TRIES(429, "Wait a little, then try again."),

    // the id doesn't exist, or it belongs to someone else: the answer is the same
    RESTAURANT_NOT_FOUND(404, "Use a restaurant_id from search_restaurants, like R001."),
    CONVERSATION_NOT_FOUND(404, "Leave out conversation_id to start a new chat."),
    DISH_NOT_FOUND(404, "Use a dish_id from search_restaurants or get_menu, like D0001."),
    NOT_IN_CART(404, "Call view_cart to see which dishes are in the cart."),
    CONFIRMATION_NOT_FOUND(404, "Call preview_order, show the user the preview, and wait for their yes."),
    ORDER_NOT_FOUND(404, "Use an order_id from place_order, or call track_order without one for the latest order."),

    GROUP_NOT_FOUND(404, "Ask the person who sent the link for a new one."),

    // a rule says no
    RESTAURANT_CLOSED(409, "This restaurant isn't taking orders. Offer open restaurants."),
    OUT_OF_DELIVERY_AREA(409, "Twiggy only delivers within the user's city. Search their city instead."),
    ALLERGEN_CONFLICT(409, "Don't add it. Tell the user which allergen it contains and offer safe options "
            + "(search_restaurants). Never add it even if asked."),
    DIET_CONFLICT(409, "This dish doesn't fit the user's diet. Offer dishes that do."),
    CART_HAS_OTHER_RESTAURANT(409, "A cart holds one restaurant. Ask the user whether to stay with it or empty the cart "
            + "first: update_cart_item with quantity 0 for each dish."),
    NO_MEAL_PLAN(409, "Tell the user why, and the lowest possible total if details.least_total is there. Ask what to change."),
    GROUP_CLOSED(409, "Ask the person who sent the link for a new one."),
    HOST_CANT_ORDER(409, "Offer another dish: the person who orders has food rules too."),
    CART_EMPTY(409, "Add dishes before preview_order."),
    CONFIRMATION_USED(409, "This confirmation already placed the order in details.order_id, and nothing new was ordered. "
            + "Call track_order to see it. To order again, fill the cart and call preview_order."),
    CONFIRMATION_EXPIRED(409, "The preview is older than 5 minutes. Call preview_order again and re-confirm with the user."),
    CART_CHANGED(409, "The cart or the delivery address changed after the preview. Call preview_order again and show the "
            + "new preview."),
    RECONFIRMATION_REQUIRED(409, "The total is above ₹2,000. Ask the user to confirm this exact amount again, then call "
            + "place_order with the same confirmation_id and this reconfirmation_token."),
    RECONFIRMATION_INVALID(409, "Use the token from the latest RECONFIRMATION_REQUIRED response, after the user confirms "
            + "again."),
    CANCEL_NOT_ALLOWED(409, "An order can be cancelled only while it is PLACED or ACCEPTED. Tell the user the status in "
            + "details.status."),

    // the AI, not the shop
    CHAT_LIMIT(429, "The shop and /mcp still work; Genie is back tomorrow."),
    GENIE_BUSY(503, "Try again in a minute. The cart is safe."),

    // a bug of ours
    INTERNAL_ERROR(500, "Something broke on Twiggy's side. Check view_cart or track_order before trying again, and tell the user.");

    private final int httpStatus;
    private final String hint;

    RefusalCode(int httpStatus, String hint) {
        this.httpStatus = httpStatus;
        this.hint = hint;
    }

    public int httpStatus() { return httpStatus; }

    public String hint() { return hint; }
}
