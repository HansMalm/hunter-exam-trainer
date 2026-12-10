package com.hunterexam.backend.service;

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

/**
 * Caps how many password reset emails the whole app sends in any hour, so a
 * burst of requests for many addresses cannot use up the mail provider's
 * sending quota. Works alongside {@link PasswordResetRateLimiter}, which limits
 * requests per address.
 * <p>
 * Only emails that are about to be sent count, so requests for unknown
 * addresses don't use up the budget. Like the per-address limiter, the counter
 * lives in memory <b>per application instance</b> and is cleared on restart.
 * When the budget runs out, one warning (without any address) is logged per
 * burst, so it can be noticed without flooding the log.
 */
@Component
public class PasswordResetEmailBudget {

    private static final Duration HOUR = Duration.ofHours(1);

    private static final Logger log = LoggerFactory.getLogger(PasswordResetEmailBudget.class);

    private final int maxEmailsPerHour;
    private final Clock clock;
    // Send times of the last hour, oldest first. Only touched while holding this instance's monitor.
    private final Deque<Instant> recentEmails = new ArrayDeque<>();
    // Set when the budget runs out, so the warning is logged once per burst, not per request.
    private boolean exhaustedWarned;

    @Autowired
    public PasswordResetEmailBudget(
            @Value("${app.password-reset.max-emails-per-hour:10}") int maxEmailsPerHour) {
        this(maxEmailsPerHour, Clock.systemUTC());
    }

    /**
     * Creates a budget with an injectable clock. Production wiring uses the constructor
     * above; tests use this one to move time forward without sleeping.
     *
     * @param maxEmailsPerHour maximum reset emails the whole app sends in any hour, at least one
     * @param clock            time source for the hour
     */
    public PasswordResetEmailBudget(int maxEmailsPerHour, Clock clock) {
        this.maxEmailsPerHour = Math.max(1, maxEmailsPerHour);
        this.clock = clock;
    }

    /**
     * Books one reset email. Call it only when an email is about to be sent.
     *
     * @return {@code true} if the email may be sent, {@code false} if the hourly budget is used up
     */
    public boolean tryAcquire() {
        synchronized (this) {
            Instant now = clock.instant();
            while (!recentEmails.isEmpty() && !recentEmails.getFirst().plus(HOUR).isAfter(now)) {
                recentEmails.removeFirst();
            }
            if (recentEmails.size() >= maxEmailsPerHour) {
                if (!exhaustedWarned) {
                    log.warn("Password reset emails paused: the app-wide limit of {} per hour is reached",
                            maxEmailsPerHour);
                    exhaustedWarned = true;
                }
                return false;
            }
            exhaustedWarned = false;
            recentEmails.addLast(now);
            return true;
        }
    }

    /**
     * Gives back the latest booked email, for an email that could not be sent.
     */
    public void release() {
        synchronized (this) {
            recentEmails.pollLast();
        }
    }
}
