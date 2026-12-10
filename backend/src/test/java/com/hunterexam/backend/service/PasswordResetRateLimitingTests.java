package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.TooManyRequestsException;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the forgot-password limit end to end through {@link PasswordResetService}
 * with a real limiter and a controlled clock. The email service is always mocked,
 * so no email can leave the test run.
 */
@ExtendWith(MockitoExtension.class)
class PasswordResetRateLimitingTests {

    private static final String EMAIL = "student@example.test";
    private static final String UNKNOWN_EMAIL = "unknown@example.test";
    private static final long WINDOW_SECONDS = 60;
    private static final String REJECTED_MESSAGE = "Too many password reset requests. Please try again later.";

    @Mock UserRepository users;
    @Mock PasswordResetEmailService emails;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final MutableClock clock = new MutableClock();
    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(users, encoder, emails,
                new PasswordResetRateLimiter(WINDOW_SECONDS, 3, 1000, clock));
        user = new User();
        user.setEmail(EMAIL);
        user.setRole(Role.STUDENT);
        user.setPassword(encoder.encode("old-password"));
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

        TooManyRequestsException rejected =
                assertThrows(TooManyRequestsException.class, () -> service.requestReset(EMAIL));

        assertEquals(REJECTED_MESSAGE, rejected.getMessage());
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

        assertThrows(TooManyRequestsException.class, () -> service.requestReset(EMAIL));

        assertEquals(hashAfterFirstRequest, user.getPasswordResetTokenHash());
        assertEquals(expiryAfterFirstRequest, user.getPasswordResetExpiresAt());
        verify(users, times(1)).save(any());
    }

    @Test
    void registeredAndUnregisteredAddressesShareOneLimitAndOneMessage() {
        when(users.findByEmailForPasswordReset(EMAIL)).thenReturn(Optional.of(user));
        when(users.findByEmailForPasswordReset(UNKNOWN_EMAIL)).thenReturn(Optional.empty());

        service.requestReset(EMAIL);
        String registeredMessage =
                assertThrows(TooManyRequestsException.class, () -> service.requestReset(EMAIL)).getMessage();

        service.requestReset(UNKNOWN_EMAIL);
        String unregisteredMessage =
                assertThrows(TooManyRequestsException.class, () -> service.requestReset(UNKNOWN_EMAIL)).getMessage();

        assertEquals(REJECTED_MESSAGE, registeredMessage);
        assertEquals(registeredMessage, unregisteredMessage);
        verify(emails, times(1)).sendPasswordReset(anyString(), anyString());
    }

    @Test
    void resetFlowStillWorksForAnAllowedRequest() {
        String token = registeredAndRequestedToken();
        assertThrows(TooManyRequestsException.class, () -> service.requestReset(EMAIL));

        String hash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(hash)).thenReturn(Optional.of(user));

        service.resetPassword(token, "new-password");

        assertTrue(encoder.matches("new-password", user.getPassword()));
        assertNull(user.getPasswordResetTokenHash());
        assertNull(user.getPasswordResetExpiresAt());
    }
}
