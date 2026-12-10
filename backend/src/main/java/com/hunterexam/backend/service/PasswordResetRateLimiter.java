package com.hunterexam.backend.service;

import com.hunterexam.backend.exception.TooManyRequestsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Limits password reset requests per email address with two rules: at least
 * one time window between two requests, and at most {@code maxPerDay} requests
 * in any 24 hours.
 * <p>
 * The counter lives in memory only, so no database table, cache or extra
 * dependency is needed. The limit is therefore <b>per application instance</b>
 * and is cleared on restart; several instances behind a load balancer count
 * independently. Request times older than 24 hours are dropped on every check
 * and at most {@code maxTrackedEmails} addresses are remembered at once (the
 * address with the oldest latest request is dropped first), so memory stays
 * bounded even if a client requests resets for many different addresses.
 * <p>
 * Addresses are trimmed and lower-cased before comparison, which stops casing
 * or padding variants from opening a second slot. Neither addresses nor reset
 * tokens are ever written to the log.
 */
@Component
public class PasswordResetRateLimiter {

    /** Same text for registered and unregistered addresses, so the response never reveals account existence. */
    private static final String REJECTED_MESSAGE =
            "Too many password reset requests. Please try again later.";

    private static final Duration DAY = Duration.ofHours(24);

    private static final Logger log = LoggerFactory.getLogger(PasswordResetRateLimiter.class);

    private final Duration window;
    private final int maxPerDay;
    private final int maxTrackedEmails;
    private final Clock clock;
    // Accepted request times of the last 24 hours per normalized email, oldest first.
    // Only touched while holding this instance's monitor.
    private final Map<String, Deque<Instant>> requestsByNormalizedEmail = new HashMap<>();

    @Autowired
    public PasswordResetRateLimiter(
            @Value("${app.password-reset.rate-limit-window-seconds:60}") long windowSeconds,
            @Value("${app.password-reset.rate-limit-max-per-day:3}") int maxPerDay,
            @Value("${app.password-reset.rate-limit-max-tracked-emails:10000}") int maxTrackedEmails) {
        this(windowSeconds, maxPerDay, maxTrackedEmails, Clock.systemUTC());
    }

    /**
     * Creates a limiter with an injectable clock. Production wiring uses the constructor
     * above; tests use this one to move time forward without sleeping.
     *
     * @param windowSeconds    minimum time between two requests for one address, at least one second
     * @param maxPerDay        maximum requests for one address in any 24 hours, at least one
     * @param maxTrackedEmails upper bound on remembered addresses, at least one
     * @param clock            time source used for both rules
     */
    public PasswordResetRateLimiter(long windowSeconds, int maxPerDay, int maxTrackedEmails, Clock clock) {
        this.window = Duration.ofSeconds(Math.max(1, windowSeconds));
        this.maxPerDay = Math.max(1, maxPerDay);
        this.maxTrackedEmails = Math.max(1, maxTrackedEmails);
        this.clock = clock;
    }

    /**
     * Books one request for the address if both rules allow it.
     * <p>
     * The check and the booking run as a single atomic step, so concurrent requests
     * for the same address cannot both pass and trigger duplicate emails.
     *
     * @param email address as submitted by the client
     * @return {@code true} if the request was booked, {@code false} if a rule refused it
     */
    public boolean tryAcquire(String email) {
        String key = normalize(email);
        synchronized (this) {
            Instant now = clock.instant();
            discardExpired(now);
            Deque<Instant> requests = requestsByNormalizedEmail.get(key);
            if (requests != null && isRefused(requests, now)) {
                // No address and no token here: logs must stay free of both.
                log.debug("Forgot-password request refused by the per-address limit");
                return false;
            }
            if (requests == null) {
                makeRoom();
                requests = new ArrayDeque<>();
                requestsByNormalizedEmail.put(key, requests);
            }
            requests.addLast(now);
            return true;
        }
    }

    /**
     * Same as {@link #tryAcquire(String)}, but throws when refused.
     *
     * @param email address as submitted by the client
     * @throws TooManyRequestsException when a rule refuses the request
     */
    public void check(String email) {
        if (!tryAcquire(email)) {
            throw new TooManyRequestsException(REJECTED_MESSAGE);
        }
    }

    /**
     * @return how many addresses are currently remembered; used by tests and monitoring
     */
    int trackedEmailCount() {
        synchronized (this) {
            return requestsByNormalizedEmail.size();
        }
    }

    static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isRefused(Deque<Instant> requests, Instant now) {
        boolean insideWindow = requests.getLast().plus(window).isAfter(now);
        boolean dailyLimitReached = requests.size() >= maxPerDay;
        return insideWindow || dailyLimitReached;
    }

    private void discardExpired(Instant now) {
        requestsByNormalizedEmail.values().removeIf(requests -> {
            while (!requests.isEmpty() && !requests.getFirst().plus(DAY).isAfter(now)) {
                requests.removeFirst();
            }
            return requests.isEmpty();
        });
    }

    private void makeRoom() {
        while (requestsByNormalizedEmail.size() >= maxTrackedEmails) {
            String oldestKey = null;
            Instant oldest = null;
            for (Map.Entry<String, Deque<Instant>> entry : requestsByNormalizedEmail.entrySet()) {
                Instant latest = entry.getValue().getLast();
                if (oldest == null || latest.isBefore(oldest)) {
                    oldestKey = entry.getKey();
                    oldest = latest;
                }
            }
            requestsByNormalizedEmail.remove(oldestKey);
        }
    }
}
