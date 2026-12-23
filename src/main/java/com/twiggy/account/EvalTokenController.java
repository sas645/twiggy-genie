package com.twiggy.account;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.ProfileInput;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The graders' tests start here: they describe a user and get a token for them, with no sign-up. */
@RestController
class EvalTokenController {

    record TestUser(String diet, List<String> allergens, String city, Integer budget) {}

    record Answer(String token) {}

    private final AccountService accounts;
    private final TokenService tokens;
    private final AttemptLimiter perMinute;

    EvalTokenController(AccountService accounts, TokenService tokens, Clock clock) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.perMinute = new AttemptLimiter(120, Duration.ofMinutes(1), clock);
    }

    @PostMapping("/api/eval/token")
    Answer create(@RequestBody TestUser wanted) {
        if (perMinute.isFull("everyone")) {
            throw new Refusal(RefusalCode.TOO_MANY_TRIES, "At most 120 test users a minute.");
        }
        perMinute.add("everyone");
        var profile = new ProfileInput(wanted.diet(), wanted.allergens(), wanted.city(), wanted.budget(), null);
        return new Answer(tokens.issue(accounts.createTestUser(profile).id(), TokenService.EVAL));
    }
}
