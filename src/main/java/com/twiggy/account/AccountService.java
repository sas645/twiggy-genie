package com.twiggy.account;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.ProfileInput;
import com.twiggy.profile.ProfileService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    /** BCrypt is slow on purpose: guessing millions of passwords takes years. */
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
    private static final int LONGEST_EMAIL = 254;
    private static final String HASH_OF_NOBODY = BCRYPT.encode("nobody has this password");

    private final UserRepository users;
    private final ProfileService profiles;
    private final Clock clock;
    private final AttemptLimiter wrongLogins;

    AccountService(UserRepository users, ProfileService profiles, Clock clock) {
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
        if (cleanEmail.length() > LONGEST_EMAIL || !cleanEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new Refusal(RefusalCode.INVALID_EMAIL, "This doesn't look like an email address.");
        }
        // BCrypt reads at most 72 bytes, and a letter like ह takes three
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new Refusal(RefusalCode.INVALID_PASSWORD, "The password is too short or too long.");
        }
        if (users.existsByEmail(cleanEmail)) {
            throw new Refusal(RefusalCode.EMAIL_TAKEN, "This email already has an account.");
        }
        try {
            return create(User.Kind.member, name.strip(), cleanEmail, BCRYPT.encode(password), profile);
        } catch (DataIntegrityViolationException sameEmail) {       // two sign-ups at once: the database lets only one in
            throw new Refusal(RefusalCode.EMAIL_TAKEN, "This email already has an account.");
        }
    }

    User logIn(String email, String password) {
        String cleanEmail = clean(email);
        if (cleanEmail.length() > LONGEST_EMAIL) {      // nobody has one, and the limiter would keep it in memory
            throw new Refusal(RefusalCode.WRONG_LOGIN, "The email or the password is wrong.");
        }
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

    public String nameOf(Long userId) {
        return users.findById(userId).orElseThrow().name();
    }

    public Language languageOf(Long userId) {
        return users.findById(userId).orElseThrow().language();
    }

    @Transactional      // the changed user is saved when this method ends
    public void speak(Long userId, Language language) {
        users.findById(userId).orElseThrow().speak(language);
    }

    AccountView view(Long userId) {
        return AccountView.of(users.findById(userId).orElseThrow(), profiles.of(userId));
    }

    private User create(User.Kind kind, String name, String email, String passwordHash, ProfileInput profile) {
        User user = users.save(new User(kind, name, email, passwordHash, clock.instant()));
        profiles.create(user.id(), profile == null ? ProfileInput.EMPTY : profile);
        return user;
    }

    private static String clean(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
