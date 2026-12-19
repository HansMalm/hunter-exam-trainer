package com.hunterexam.backend.service;

import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Unit tests of the background sender, called directly (no Spring, no background thread).
 */
@ExtendWith(MockitoExtension.class)
class PasswordResetEmailSenderTests {

    private static final String TOKEN = "a".repeat(43);
    private static final PasswordResetEmailRequested EVENT =
            new PasswordResetEmailRequested(7L, "student@example.test", TOKEN, " Student@Example.test ");

    @Mock PasswordResetEmailService emails;
    @Mock UserRepository users;
    @Mock PasswordResetRateLimiter rateLimiter;
    @Mock PasswordResetEmailBudget emailBudget;
    @InjectMocks PasswordResetEmailSender sender;

    @Test
    void sentEmailKeepsTheSlotsAndTheToken() {
        sender.onEmailRequested(EVENT);

        verify(emails).sendPasswordReset("student@example.test", TOKEN);
        verify(rateLimiter, never()).release(anyString());
        verify(emailBudget, never()).release();
        verify(users, never()).clearPasswordResetToken(anyLong(), anyString());
    }

    @Test
    void failedEmailGivesBothSlotsBackAndClearsThatToken() {
        doThrow(new MailSendException("Simulated delivery failure"))
                .when(emails).sendPasswordReset(anyString(), anyString());

        assertDoesNotThrow(() -> sender.onEmailRequested(EVENT));

        // The address as the client typed it, so the limiter finds the same slot.
        verify(rateLimiter).release(" Student@Example.test ");
        verify(emailBudget).release();
        verify(users).clearPasswordResetToken(7L, PasswordResetService.hashToken(TOKEN));
    }

    @Test
    void eventTextLeavesOutAddressesAndToken() {
        String text = EVENT.toString();

        assertFalse(text.contains(TOKEN));
        assertFalse(text.toLowerCase().contains("student@example.test"));
    }
}
