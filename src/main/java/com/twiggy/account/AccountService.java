package com.twiggy.account;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileInput;
import com.twiggy.profile.ProfileRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountService {

    /** BCrypt is slow on purpose: guessing millions of passwords takes years. */
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
    private static final String HASH_OF_NOBODY = BCRYPT.encode("nobody has this password");

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final Clock clock;
    private final AttemptLimiter wrongLogins;

    AccountService(UserRepository users, ProfileRepository profiles, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.clock = clock;
        this.wrongLogins = new AttemptLimiter(10, Duration.ofMinutes(15), clock);
    }

    @Transactional      // user and profile are stored together, or neither is
    public User signUp(String name, String email, String password, ProfileInput profile) {
        if (name == null || name.isBlank() || name.strip().length() > 60) {
            throw new Refusal(RefusalCode.INVALID_NAME, "Please enter your name.");
        }
        String cleanEmail = clean(email);
        if (cleanEmail.length() > 254 || !cleanEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new Refusal(RefusalCode.INVALID_EMAIL, "This doesn't look like an email address.");
        }
        // BCrypt reads at most 72 bytes, and a letter like ह takes three
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new Refusal(RefusalCode.INVALID_PASSWORD, "The password is too short or too long.");
        }
        if (users.existsByEmail(cleanEmail)) {
            throw new Refusal(RefusalCode.EMAIL_TAKEN, "This email already has an account.");
        }
        return create(User.Kind.member, name.strip(), cleanEmail, BCRYPT.encode(password), profile);
    }

    User logIn(String email, String password) {
        String cleanEmail = clean(email);
        if (wrongLogins.isFull(cleanEmail)) {
            throw new Refusal(RefusalCode.TOO_MANY_TRIES, "Too many wrong tries for this email. Wait 15 minutes.");
        }
        User user = users.findByEmail(cleanEmail).orElse(null);
        // Compare even when the email is unknown: a quicker answer would give away which emails have an account
        String hash = user == null ? HASH_OF_NOBODY : user.passwordHash();
        boolean rightPassword = BCRYPT.matches(password == null ? "" : password, hash);
        if (user == null || !rightPassword) {
            wrongLogins.add(cleanEmail);
            throw new Refusal(RefusalCode.WRONG_LOGIN, "The email or the password is wrong.");
        }
        wrongLogins.clear(cleanEmail);
        return user;
    }

    @Transactional
    public User createGuest() {
        return create(User.Kind.guest, "Guest", null, null, ProfileInput.EMPTY);
    }

    @Transactional
    public User createTestUser(ProfileInput profile) {
        return create(User.Kind.eval, "Test user", null, null, profile);
    }

    AccountView view(Long userId) {
        return AccountView.of(users.findById(userId).orElseThrow(), profiles.findById(userId).orElseThrow());
    }

    @Transactional
    public void changeProfile(Long userId, ProfileInput input) {
        profiles.findById(userId).orElseThrow().change(input);      // JPA writes the changes when the method ends
    }

    private User create(User.Kind kind, String name, String email, String passwordHash, ProfileInput profile) {
        User user = users.save(new User(kind, name, email, passwordHash, clock.instant()));
        profiles.save(new Profile(user.id(), profile == null ? ProfileInput.EMPTY : profile));
        return user;
    }

    private static String clean(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
