package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the forgot-password limits end to end through {@link PasswordResetService}
 * with a real limiter, a real email budget and a controlled clock. A refused request
 * returns like an allowed one; it just sends nothing. The email service is always mocked,
 * so no email can leave the test run.
 */
@ExtendWith(MockitoExtension.class)
class PasswordResetRateLimitingTests {

    private static final String EMAIL = "student@example.test";
    private static final String UNKNOWN_EMAIL = "unknown@example.test";
    private static final long WINDOW_SECONDS = 60;

    @Mock UserRepository users;
    @Mock PasswordResetEmailService emails;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final MutableClock clock = new MutableClock();
    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = serviceWithEmailBudget(10);
        user = new User();
        user.setEmail(EMAIL);
        user.setRole(Role.STUDENT);
        user.setPassword(encoder.encode("old-password"));
    }

    private PasswordResetService serviceWithEmailBudget(int maxEmailsPerHour) {
        PasswordResetRateLimiter limiter = new PasswordResetRateLimiter(WINDOW_SECONDS, 3, 1000, clock);
        PasswordResetEmailBudget budget = new PasswordResetEmailBudget(maxEmailsPerHour, clock);
        // The real sender, called right away instead of in the background, so the
        // tests can check the email at once.
        PasswordResetEmailSender sender = new PasswordResetEmailSender(emails, users, limiter, budget);
        return new PasswordResetService(users, encoder, emails, limiter, budget,
                event -> sender.onEmailRequested((PasswordResetEmailRequested) event));
    }

    private String registeredAndRequestedToken() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        service.requestReset(EMAIL);
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emails).sendPasswordReset(eq(EMAIL), token.capture());
        return token.getValue();
    }

    @Test
    void firstRequestForARegisteredAddressSendsExactlyOneEmail() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));

        service.requestReset(EMAIL);

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emails).sendPasswordReset(eq(EMAIL), token.capture());
        assertEquals(PasswordResetService.hashToken(token.getValue()), user.getPasswordResetTokenHash());
        assertNotNull(user.getPasswordResetExpiresAt());
    }

    @Test
    void repeatedRequestInsideTheWindowSendsNoSecondEmailAndSkipsTheAccountLookup() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        service.requestReset(EMAIL);

        service.requestReset(EMAIL);

        verify(emails, times(1)).sendPasswordReset(anyString(), anyString());
        // The limit is applied before the account is looked up at all.
        verify(users, times(1)).findByEmailForPasswordReset(EMAIL);
    }

    @Test
    void rejectedRequestDoesNotCreateOrReplaceAResetToken() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        service.requestReset(EMAIL);
        String hashAfterFirstRequest = user.getPasswordResetTokenHash();
        Instant expiryAfterFirstRequest = user.getPasswordResetExpiresAt();

        service.requestReset(EMAIL);

        assertEquals(hashAfterFirstRequest, user.getPasswordResetTokenHash());
        assertEquals(expiryAfterFirstRequest, user.getPasswordResetExpiresAt());
        verify(users, times(1)).save(any());
    }

    @Test
    void registeredAndUnregisteredAddressesShareOneLimit() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        when(users.findByEmailForPasswordReset(UNKNOWN_EMAIL)).thenReturn(Optional.empty());

        service.requestReset(EMAIL);
        service.requestReset(EMAIL);
        service.requestReset(UNKNOWN_EMAIL);
        service.requestReset(UNKNOWN_EMAIL);

        verify(emails, times(1)).sendPasswordReset(anyString(), anyString());
        // Both second requests were refused before the account lookup.
        verify(users, times(1)).findByEmailForPasswordReset(EMAIL);
        verify(users, times(1)).findByEmailForPasswordReset(UNKNOWN_EMAIL);
    }

    @Test
    void resetFlowStillWorksForAnAllowedRequest() {
        String token = registeredAndRequestedToken();
        service.requestReset(EMAIL);

        String hash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(hash)).thenReturn(Optional.of(user));

        service.resetPassword(token, "new-password");

        assertTrue(encoder.matches("new-password", user.getPassword()));
        assertNull(user.getPasswordResetTokenHash());
        assertNull(user.getPasswordResetExpiresAt());
    }

    @Test
    void failedEmailUsesUpNeitherTheAddressNorTheAppWideSlot() {
        // A budget of one email per hour: the retry only gets through if the failed send gave its slot back.
        service = serviceWithEmailBudget(1);
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        doThrow(new MailSendException("Simulated delivery failure"))
                .doNothing()
                .when(emails).sendPasswordReset(anyString(), anyString());

        service.requestReset(EMAIL);
        service.requestReset(EMAIL); // right away, same address

        verify(emails, times(2)).sendPasswordReset(eq(EMAIL), anyString());
        assertNotNull(user.getPasswordResetTokenHash());
    }

    @Test
    void usedUpEmailBudgetSendsNothingAndCreatesNoToken() {
        service = serviceWithEmailBudget(1);
        User other = new User();
        other.setEmail("other@example.test");
        other.setRole(Role.STUDENT);
        other.setPassword(encoder.encode("old-password"));
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        when(users.findByEmailForPasswordReset("other@example.test")).thenReturn(Optional.of(other));

        service.requestReset(EMAIL);
        service.requestReset("other@example.test");

        verify(emails, never()).sendPasswordReset(eq("other@example.test"), anyString());
        assertNull(other.getPasswordResetTokenHash());
        assertNull(other.getPasswordResetExpiresAt());
    }
}
