package com.hunterexam.backend.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure unit tests of the forgot-password limiter: per normalized address one
 * request per window and a daily maximum, bounded memory, atomic behaviour
 * under concurrency.
 */
class PasswordResetRateLimiterTests {

    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_PER_DAY = 3;
    private static final long DAY_SECONDS = 24 * 60 * 60;
    private static final String EMAIL = "student@example.test";

    private final MutableClock clock = new MutableClock();

    private PasswordResetRateLimiter limiter(int maxTrackedEmails) {
        return new PasswordResetRateLimiter(WINDOW_SECONDS, MAX_PER_DAY, maxTrackedEmails, clock);
    }

    @Test
    void firstRequestIsAcceptedAndASecondOneInsideTheWindowIsRejected() {
        PasswordResetRateLimiter limiter = limiter(100);

        assertTrue(limiter.tryAcquire(EMAIL));
        assertFalse(limiter.tryAcquire(EMAIL));
        assertEquals(1, limiter.trackedEmailCount());
    }

    @Test
    void addressBecomesEligibleAgainOnceTheWindowHasPassed() {
        PasswordResetRateLimiter limiter = limiter(100);
        limiter.tryAcquire(EMAIL);

        clock.advanceSeconds(59);
        assertFalse(limiter.tryAcquire(EMAIL));

        // Exactly 60 seconds after the accepted request the slot is free again.
        clock.advanceSeconds(1);
        assertTrue(limiter.tryAcquire(EMAIL));
        assertEquals(1, limiter.trackedEmailCount());
    }

    @Test
    void casingAndPaddingVariantsShareTheSameSlot() {
        PasswordResetRateLimiter limiter = limiter(100);
        limiter.tryAcquire(EMAIL);

        for (String variant : new String[]{"Student@Example.TEST", "STUDENT@EXAMPLE.TEST",
                "  student@example.test  ", "\tstudent@example.test"}) {
            assertFalse(limiter.tryAcquire(variant), variant);
        }
        assertEquals(1, limiter.trackedEmailCount());
    }

    @Test
    void dailyLimitRefusesAFourthRequestEvenWhenTheWindowHasPassed() {
        PasswordResetRateLimiter limiter = limiter(100);

        for (int i = 0; i < MAX_PER_DAY; i++) {
            assertTrue(limiter.tryAcquire(EMAIL), "request " + (i + 1));
            clock.advanceSeconds(WINDOW_SECONDS);
        }

        assertFalse(limiter.tryAcquire(EMAIL));
        assertTrue(limiter.tryAcquire("other@example.test"));
    }

    @Test
    void dailySlotFreesUpWhenTheOldestRequestIsADayOld() {
        PasswordResetRateLimiter limiter = limiter(100);
        for (int i = 0; i < MAX_PER_DAY; i++) {
            limiter.tryAcquire(EMAIL);
            clock.advanceSeconds(WINDOW_SECONDS);
        }
        // Now 3 minutes after the first request; jump to 1 second before it is 24 hours old.
        clock.advanceSeconds(DAY_SECONDS - MAX_PER_DAY * WINDOW_SECONDS - 1);
        assertFalse(limiter.tryAcquire(EMAIL));

        clock.advanceSeconds(1);
        assertTrue(limiter.tryAcquire(EMAIL));
        assertFalse(limiter.tryAcquire(EMAIL), "only the oldest request has expired");
    }

    @Test
    void differentAddressesAreCountedSeparately() {
        PasswordResetRateLimiter limiter = limiter(100);

        assertTrue(limiter.tryAcquire("first@example.test"));
        assertTrue(limiter.tryAcquire("second@example.test"));

        assertEquals(2, limiter.trackedEmailCount());
    }

    @Test
    void rememberedAddressesNeverExceedTheConfiguredCap() {
        PasswordResetRateLimiter limiter = limiter(3);

        for (int i = 0; i < 200; i++) {
            String address = "student" + i + "@example.test";
            assertTrue(limiter.tryAcquire(address));
            assertTrue(limiter.trackedEmailCount() <= 3,
                    "tracked addresses must stay bounded, was " + limiter.trackedEmailCount());
        }
    }

    @Test
    void addressesAreForgottenOnceTheirRequestsAreADayOld() {
        PasswordResetRateLimiter limiter = limiter(100);
        limiter.tryAcquire(EMAIL);
        limiter.tryAcquire("other@example.test");
        assertEquals(2, limiter.trackedEmailCount());

        // Request times are kept for 24 hours, so the daily limit can count them.
        clock.advanceSeconds(DAY_SECONDS);

        limiter.tryAcquire("fresh@example.test");
        assertEquals(1, limiter.trackedEmailCount());
    }

    @Test
    void concurrentChecksAcceptExactlyOneRequest() throws Exception {
        PasswordResetRateLimiter limiter = limiter(100);
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        try (var executor = Executors.newFixedThreadPool(threads)) {
            Callable<Boolean> task = () -> {
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return limiter.tryAcquire(EMAIL);
            };
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(task));
            }
            start.countDown();
            for (Future<Boolean> future : futures) {
                if (future.get(15, TimeUnit.SECONDS)) {
                    accepted.incrementAndGet();
                } else {
                    rejected.incrementAndGet();
                }
            }
        }

        assertEquals(1, accepted.get());
        assertEquals(threads - 1, rejected.get());
        assertEquals(1, limiter.trackedEmailCount());
    }
}
