package com.twiggy.account;

import java.time.Duration;
import org.springframework.http.ResponseCookie;

/** The browser keeps its token in a cookie, so that no script on the page can read it. */
public final class LoginCookie {

    public static final String NAME = "twiggy";

    static String with(String token) {
        return cookie(token, TokenService.LIFETIME);
    }

    static String empty() {
        return cookie("", Duration.ZERO);       // an age of zero tells the browser to delete it
    }

    private static String cookie(String value, Duration age) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)         // page scripts can't read it
                .secure(true)           // only sent over https (browsers make an exception for localhost)
                .sameSite("Strict")     // never sent when another website makes the request
                .path("/")
                .maxAge(age)
                .build().toString();
    }

    private LoginCookie() {}
}
