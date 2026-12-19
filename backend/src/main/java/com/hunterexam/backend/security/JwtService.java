package com.hunterexam.backend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    /** How long a token is valid: 14 days. Package-private so the tests in this package can use it. */
    static final long TOKEN_LIFETIME_MILLIS = 1000L * 60 * 60 * 24 * 14;

    /**
     * How old a token must be before a request triggers a refresh:
     * 1/60 of the lifetime (about 5.6 hours for a 14-day token).
     * <p>
     * A refreshed token is valid for a full lifetime from that request, so a
     * student is logged out between "lifetime - refresh age" and "lifetime"
     * after their last request: about 13 days 18 hours to 14 days, so about
     * 14 days. Written as a share of the lifetime so a shortened lifetime
     * (e.g. for a manual test) keeps the same behaviour.
     */
    private static final long REFRESH_AFTER_MILLIS = TOKEN_LIFETIME_MILLIS / 60;

    @Value("${jwt.secret}")
    private String secret;
    private final Clock clock;

    public JwtService() {
        this(Clock.systemDefaultZone());
    }

    JwtService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Issues a token that only identifies the user (email as subject). It holds
     * no role: access is read from the database on every request (see
     * {@code UserExistsJwtAuthenticationConverter}), so a role change applies
     * immediately and a token can't carry an out-of-date role.
     */
    public String generateToken(String email) {

        SecretKey key = Keys.hmacShaKeyFor(
            Decoders.BASE64.decode(secret)
        );
        Instant now = clock.instant();

        return Jwts.builder()
            .subject(email)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(TOKEN_LIFETIME_MILLIS)))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    /**
     * Returns a freshly issued token when the given token is older than
     * {@link #REFRESH_AFTER_MILLIS}, or empty when the token is still fresh
     * enough that a refresh would only add churn.
     */
    public Optional<String> refreshIfStale(Jwt token) {
        Instant issuedAt = token.getIssuedAt();
        if (issuedAt == null) {
            return Optional.empty();
        }
        Duration age = Duration.between(issuedAt, clock.instant());
        if (age.toMillis() < REFRESH_AFTER_MILLIS) {
            return Optional.empty();
        }
        String email = token.getSubject();
        if (email == null) {
            return Optional.empty();
        }
        return Optional.of(generateToken(email));
    }
}
