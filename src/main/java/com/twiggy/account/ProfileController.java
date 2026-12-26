package com.twiggy.account;

import com.twiggy.profile.ProfileInput;
import com.twiggy.profile.ProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in person's own profile and key. No address here takes a user id, so nobody can ask for someone else's. */
@RestController
class ProfileController {

    record Key(String token) {}

    record Wish(String language) {}

    private final AccountService accounts;
    private final ProfileService profiles;
    private final TokenService tokens;

    ProfileController(AccountService accounts, ProfileService profiles, TokenService tokens) {
        this.accounts = accounts;
        this.profiles = profiles;
        this.tokens = tokens;
    }

    @GetMapping("/api/profile")
    AccountView read(@AuthenticationPrincipal Long userId) {
        return accounts.view(userId);
    }

    @PutMapping("/api/profile")
    AccountView change(@AuthenticationPrincipal Long userId, @RequestBody ProfileInput input) {
        profiles.change(userId, input);
        return accounts.view(userId);
    }

    /** Only Genie's language. It has its own address, so that the food rules can't change by accident. */
    @PutMapping("/api/profile/language")
    AccountView speak(@AuthenticationPrincipal Long userId, @RequestBody Wish wish) {
        accounts.speak(userId, Language.read(wish.language()));
        return accounts.view(userId);
    }

    /** A key for Claude, Cursor or another assistant. It is shown once; a new one ends the old one. */
    @PostMapping("/api/tokens")
    Key newAppKey(@AuthenticationPrincipal Long userId) {
        return new Key(tokens.replaceAppKey(userId));
    }
}
