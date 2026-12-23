package com.twiggy.account;

import com.twiggy.profile.ProfileInput;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    AuthController(AccountService accounts, TokenService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/signup")
    ResponseEntity<AccountView> signUp(@RequestBody SignUp form) {
        return signedIn(HttpStatus.CREATED, accounts.signUp(form.name(), form.email(), form.password(), form.profile()));
    }

    @PostMapping("/login")
    ResponseEntity<AccountView> logIn(@RequestBody LogIn form) {
        return signedIn(HttpStatus.OK, accounts.logIn(form.email(), form.password()));
    }

    @PostMapping("/guest")
    ResponseEntity<AccountView> guest() {
        return signedIn(HttpStatus.CREATED, accounts.createGuest());
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logOut(@CookieValue(name = LoginCookie.NAME, required = false) String token) {
        if (token != null) {
            tokens.delete(token);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, LoginCookie.empty()).build();
    }

    private ResponseEntity<AccountView> signedIn(HttpStatus status, User user) {
        String token = tokens.issue(user.id(), TokenService.WEB);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, LoginCookie.with(token))
                .body(accounts.view(user.id()));
    }
}
