package com.twiggy.common;

/**
 * Every reason Twiggy can say no. Programs rely on the code, so it never changes. The hint tells the reader, often an AI
 * assistant, what to do next. The number is the HTTP status that the REST API answers with.
 */
public enum RefusalCode {

    // the request itself is wrong
    INVALID_REQUEST(400, "Send numbers as 300 and yes or no as true or false."),
    INVALID_DIET(400, "Use veg, jain, eggetarian or nonveg."),
    UNSUPPORTED_CITY(400, "Use Bengaluru, Chennai, Delhi, Hyderabad, Mumbai or Pune."),
    INVALID_BUDGET(400, "The budget is a whole number of rupees, 1 or more."),
    INVALID_ALLERGENS(400, "Send at most 30 words."),
    INVALID_ADDRESS(400, "Use at most 300 characters."),
    INVALID_NAME(400, "Use 1 to 60 characters."),
    INVALID_EMAIL(400, "Use an address like asha@example.com."),
    INVALID_PASSWORD(400, "Use 8 to 72 characters."),

    // who is calling
    NOT_SIGNED_IN(401, "Send the header Authorization: Bearer <token>. POST /api/eval/token gives a test token."),
    WRONG_LOGIN(401, "Check both and try again."),
    EMAIL_TAKEN(409, "Log in instead, or use another email."),
    TOO_MANY_TRIES(429, "Wait a little, then try again."),

    // the id doesn't exist, or it belongs to someone else: the answer is the same
    RESTAURANT_NOT_FOUND(404, "Use a restaurant_id from search_restaurants, like R001."),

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
