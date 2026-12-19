package com.hunterexam.backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the sliding session rule in {@link JwtService#refreshIfStale}.
 * The service gets a fixed clock, so "now" is the same moment in every
 * test and token ages are exact.
 */
class JwtServiceRefreshTests {

    // Same test-only secret as in application-test.properties
    private static final String SECRET =
            "0123456789012345678901234567890123456789012345678901234567890123";

    /** The moment the request arrives, as seen by the service. */
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    /**
     * Token ages below are shares of the lifetime, like the refresh rule
     * itself (refresh after 1/60 of it), so the tests keep working if the
     * lifetime changes.
     */
    private static final long LIFETIME_SECONDS = JwtService.TOKEN_LIFETIME_MILLIS / 1000;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(Clock.fixed(NOW, ZoneOffset.UTC));
        // In the app, Spring fills the private "secret" field from @Value("${jwt.secret}")
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
    }

    /** A token as the filter would hand it over, issued the given number of seconds before NOW. */
    private Jwt tokenIssuedSecondsAgo(long seconds) {
        Instant iat = NOW.minusSeconds(seconds);
        return Jwt.withTokenValue("dummy")
            .header("alg", "HS256")
            .subject("student@example.test")
            .issuedAt(iat)
            .expiresAt(iat.plusMillis(JwtService.TOKEN_LIFETIME_MILLIS))
            .build();
    }

    /** Reads a token back with the service's secret, checking expiry against NOW instead of the real time. */
    private Claims readToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        return Jwts.parser()
            .verifyWith(key)
            .clock(() -> Date.from(NOW))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    /** The refreshed token must start a new full lifetime from this request, for the same user. */
    private void assertValidForAnotherLifetimeFromNow(Optional<String> refreshed) {
        assertThat(refreshed).isPresent();
        Claims claims = readToken(refreshed.get());
        assertThat(claims.getIssuedAt().toInstant()).isEqualTo(NOW);
        assertThat(claims.getExpiration().toInstant())
            .isEqualTo(NOW.plusMillis(JwtService.TOKEN_LIFETIME_MILLIS));
        assertThat(claims.getSubject()).isEqualTo("student@example.test");
    }

    @Test
    void freshTokenIsNotRefreshed() {
        // Half the refresh age: too young to be refreshed
        Optional<String> refreshed = jwtService.refreshIfStale(tokenIssuedSecondsAgo(LIFETIME_SECONDS / 120));
        assertThat(refreshed).isEmpty();
    }

    @Test
    void tokenNearEndOfLifeGetsAFullLifetime() {
        // One minute before it expires
        Optional<String> refreshed = jwtService.refreshIfStale(tokenIssuedSecondsAgo(LIFETIME_SECONDS - 60));
        assertValidForAnotherLifetimeFromNow(refreshed);
    }

    @Test
    void tokenWellBeforeEndOfLifeGetsAFullLifetime() {
        // A sixth of its lifetime: well past the refresh age, far from expiry
        Optional<String> refreshed = jwtService.refreshIfStale(tokenIssuedSecondsAgo(LIFETIME_SECONDS / 6));
        assertValidForAnotherLifetimeFromNow(refreshed);
    }

    @Test
    void tokenWithoutIatIsNotRefreshed() {
        Jwt noIat = Jwt.withTokenValue("dummy")
            .header("alg", "HS256")
            .subject("student@example.test")
            .build();
        assertThat(jwtService.refreshIfStale(noIat)).isEmpty();
    }
}
