package com.hunterexam.backend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure unit tests of the app-wide hourly budget for password reset emails.
 */
class PasswordResetEmailBudgetTests {

    private static final int MAX_EMAILS_PER_HOUR = 10;
    private static final long HOUR_SECONDS = 60 * 60;

    private final MutableClock clock = new MutableClock();
    private final PasswordResetEmailBudget budget = new PasswordResetEmailBudget(MAX_EMAILS_PER_HOUR, clock);

    @Test
    void refusesEmailsOverTheHourlyMaximum() {
        for (int i = 0; i < MAX_EMAILS_PER_HOUR; i++) {
            assertTrue(budget.tryAcquire(), "email " + (i + 1));
        }

        assertFalse(budget.tryAcquire());
    }

    @Test
    void slotFreesUpWhenTheOldestEmailIsAnHourOld() {
        budget.tryAcquire();
        clock.advanceSeconds(60);
        for (int i = 1; i < MAX_EMAILS_PER_HOUR; i++) {
            budget.tryAcquire();
        }

        clock.advanceSeconds(HOUR_SECONDS - 60 - 1);
        assertFalse(budget.tryAcquire());

        clock.advanceSeconds(1);
        assertTrue(budget.tryAcquire());
        assertFalse(budget.tryAcquire(), "only the oldest email has expired");
    }
}
