package com.twiggy.account;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.ProfileInput;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Signing in and out on the website. The answer never contains the token: it travels in the cookie. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    record SignUp(String name, String email, String password, ProfileInput profile) {}

    record LogIn(String email, String password) {}

    private final AccountService accounts;
    private final TokenService tokens;
    private final AttemptLimiter perMinute;

    AuthController(AccountService accounts, TokenService tokens, Clock clock) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.perMinute = new AttemptLimiter(60, Duration.ofMinutes(1), clock);
    }

    @PostMapping("/signup")
    ResponseEntity<AccountView> signUp(@RequestBody SignUp form) {
        countNewAccount("signup");
        return signedIn(HttpStatus.CREATED, accounts.signUp(form.name(), form.email(), form.password(), form.profile()));
    }

    @PostMapping("/login")
    ResponseEntity<AccountView> logIn(@RequestBody LogIn form) {
        return signedIn(HttpStatus.OK, accounts.logIn(form.email(), form.password()));
    }

    @PostMapping("/guest")
    ResponseEntity<AccountView> guest() {
        countNewAccount("guest");
        return signedIn(HttpStatus.CREATED, accounts.createGuest());
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logOut(@CookieValue(name = LoginCookie.NAME, required = false) String cookie,
                                @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String header) {
        String key = TokenService.inHeader(header);
        if (key != null) {
            tokens.delete(key);
        }
        if (cookie != null) {
            tokens.delete(cookie);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, LoginCookie.empty()).build();
    }

    /** A script that makes accounts all day would fill the free database. */
    private void countNewAccount(String kind) {
        if (perMinute.isFull(kind)) {
            throw new Refusal(RefusalCode.TOO_MANY_TRIES, "Too many new accounts at the moment.");
        }
        perMinute.add(kind);
    }

    private ResponseEntity<AccountView> signedIn(HttpStatus status, User user) {
        String token = tokens.issue(user.id(), TokenService.WEB);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, LoginCookie.with(token))
                .body(accounts.view(user.id()));
    }
}
