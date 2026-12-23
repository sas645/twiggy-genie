package com.twiggy.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One kind of token for everyone: the website, the graders' tests and AI assistants. It is a long random text that says
 * nothing by itself. We store only its SHA-256 hash, so a stolen database can't be used to sign in.
 */
@Service
public class TokenService {

    static final String WEB = "web";
    static final String EVAL = "eval";
    static final String APP = "app";
    static final Duration LIFETIME = Duration.ofDays(60);

    private static final String BEARER = "Bearer ";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ApiTokenRepository tokens;
    private final Clock clock;

    TokenService(ApiTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Makes a token. The caller gets the only copy. */
    String issue(Long userId, String label) {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String token = "tw_" + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        Instant now = clock.instant();
        tokens.save(new ApiToken(userId, hash(token), label, now, now.plus(LIFETIME)));
        return token;
    }

    /** One key per user for Claude, Cursor and the like. A new one ends the old one, so a leaked key can be replaced. */
    @Transactional
    String replaceAppKey(Long userId) {
        tokens.deleteByUserIdAndLabel(userId, APP);
        return issue(userId, APP);
    }

    /** The token in an "Authorization: Bearer ..." header, or null when there is none. */
    public static String inHeader(String header) {
        boolean isBearer = header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length());
        return isBearer ? header.substring(BEARER.length()).strip() : null;
    }

    /** The user a token belongs to, or nothing when it is unknown or too old. */
    public Optional<Long> findUser(String token) {
        return tokens.findByTokenHash(hash(token))
                .filter(found -> found.expiresAt().isAfter(clock.instant()))
                .map(ApiToken::userId);
    }

    @Transactional
    void delete(String token) {
        tokens.deleteByTokenHash(hash(token));
    }

    private static String hash(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java has SHA-256", impossible);
        }
    }
}
