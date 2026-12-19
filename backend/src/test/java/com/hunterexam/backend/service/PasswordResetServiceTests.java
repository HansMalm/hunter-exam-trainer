package com.hunterexam.backend.service;

import com.hunterexam.backend.dto.AdminResetLinkResponse;
import com.hunterexam.backend.dto.LoginRequest;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.InvalidResetTokenException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTests {
    @Mock UserRepository users;
    @Mock PasswordResetEmailService emails;
    @Mock PasswordResetRateLimiter rateLimiter;
    @Mock PasswordResetEmailBudget emailBudget;
    @Mock JwtService jwt;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        // The real sender, called right away instead of in the background, so the
        // tests can check the email at once.
        PasswordResetEmailSender sender = new PasswordResetEmailSender(emails, users, rateLimiter, emailBudget);
        service = new PasswordResetService(users, encoder, emails, rateLimiter, emailBudget,
                event -> sender.onEmailRequested((PasswordResetEmailRequested) event));
        // The limits have their own tests; here every request is allowed.
        lenient().when(rateLimiter.tryAcquire(anyString())).thenReturn(true);
        lenient().when(emailBudget.tryAcquire()).thenReturn(true);
        user = new User();
        user.setEmail("student@example.test");
        user.setRole(Role.STUDENT);
        user.setPassword(encoder.encode("old-password"));
    }

    private String requestToken() {
        when(users.findByEmailForPasswordReset(user.getEmail())).thenReturn(Optional.of(user));
        service.requestReset(user.getEmail());
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emails).sendPasswordReset(eq(user.getEmail()), token.capture());
        return token.getValue();
    }

    @Test
    void creates256BitTokenStoresOnlyHashAndDoesNotChangePassword() {
        String oldPassword = user.getPassword();
        Instant before = Instant.now();
        String token = requestToken();
        assertEquals(32, Base64.getUrlDecoder().decode(token).length);
        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(64, user.getPasswordResetTokenHash().length());
        assertEquals(PasswordResetService.hashToken(token), user.getPasswordResetTokenHash());
        assertNotEquals(token, user.getPasswordResetTokenHash());
        assertEquals(oldPassword, user.getPassword());
        assertTrue(user.getPasswordResetExpiresAt().isAfter(before.plusSeconds(1799)));
        assertTrue(user.getPasswordResetExpiresAt().isBefore(Instant.now().plusSeconds(1801)));
    }

    @Test
    void unknownAndGoogleOnlyAccountsSendNoEmail() {
        service.requestReset("unknown@example.test");
        user.setPasswordLoginEnabled(false);
        when(users.findByEmailForPasswordReset(user.getEmail())).thenReturn(Optional.of(user));
        service.requestReset(user.getEmail());
        verifyNoInteractions(emails);
        verify(users, never()).save(any());
    }

    @Test
    void replacementGeneratesDifferentTokenAndInvalidatesOldOne() {
        String first = requestToken();
        String firstHash = user.getPasswordResetTokenHash();
        reset(emails);
        String second = requestToken();
        assertNotEquals(first, second);
        assertNotEquals(firstHash, user.getPasswordResetTokenHash());
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(first, "new-password"));
    }

    @Test
    void validTokenEncodesPasswordConsumesTokenAndAllowsLogin() {
        String token = requestToken();
        String hash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(hash)).thenAnswer(invocation ->
                hash.equals(user.getPasswordResetTokenHash()) ? Optional.of(user) : Optional.empty());
        service.resetPassword(token, "new-password");
        assertNotEquals("new-password", user.getPassword());
        assertTrue(encoder.matches("new-password", user.getPassword()));
        assertFalse(encoder.matches("old-password", user.getPassword()));
        assertNull(user.getPasswordResetTokenHash());
        assertNull(user.getPasswordResetExpiresAt());
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "another-password"));
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(jwt.generateToken(user.getEmail())).thenReturn("login-jwt");
        LoginRequest login = new LoginRequest();
        login.setEmail(user.getEmail());
        login.setPassword("new-password");
        assertEquals("login-jwt", new AuthService(users, encoder, jwt).login(login));
    }

    @Test
    void expiredTokenCannotChangePassword() {
        String token = requestToken();
        user.setPasswordResetExpiresAt(Instant.now().minusSeconds(1));
        String oldPassword = user.getPassword();
        when(users.findByPasswordResetTokenHash(user.getPasswordResetTokenHash())).thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "new-password"));
        assertEquals(oldPassword, user.getPassword());
    }

    @Test
    void invalidAndAlreadyUsedTokensAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword("invalid", "new-password"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword("a".repeat(43), "new-password"));
        verify(users, never()).save(any());
    }

    @Test
    void smtpFailureDoesNotEscapeOrChangePasswordAndClearsToken() {
        when(users.findByEmailForPasswordReset(user.getEmail())).thenReturn(Optional.of(user));
        doThrow(new MailSendException("Simulated delivery failure")).when(emails).sendPasswordReset(anyString(), anyString());
        String oldPassword = user.getPassword();
        assertDoesNotThrow(() -> service.requestReset(user.getEmail()));
        // The sender clears the token in the database, only if it is still the one it sent.
        verify(users).clearPasswordResetToken(user.getId(), user.getPasswordResetTokenHash());
        assertEquals(oldPassword, user.getPassword());
    }

    private String adminLinkToken() {
        user.setId(7L);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        when(emails.resetLink(anyString())).thenAnswer(invocation ->
                "http://app.test/reset-password#token=" + invocation.getArgument(0));
        AdminResetLinkResponse response = service.createAdminResetLink(7L);
        assertEquals(user.getPasswordResetExpiresAt(), response.expiresAt());
        return response.link().substring(response.link().indexOf("#token=") + 7);
    }

    @Test
    void adminLinkWorksOnceAndSendsNoEmail() {
        String token = adminLinkToken();
        verify(emails, never()).sendPasswordReset(anyString(), anyString());
        String hash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(hash)).thenAnswer(invocation ->
                hash.equals(user.getPasswordResetTokenHash()) ? Optional.of(user) : Optional.empty());
        service.resetPassword(token, "new-password");
        assertTrue(encoder.matches("new-password", user.getPassword()));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "another-password"));
    }

    @Test
    void expiredAdminLinkCannotChangePassword() {
        String token = adminLinkToken();
        user.setPasswordResetExpiresAt(Instant.now().minusSeconds(1));
        String oldPassword = user.getPassword();
        when(users.findByPasswordResetTokenHash(user.getPasswordResetTokenHash())).thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "new-password"));
        assertEquals(oldPassword, user.getPassword());
    }

    @Test
    void adminLinkForUnknownUserIsNotFound() {
        when(users.findById(99L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.createAdminResetLink(99L));
    }

    @Test
    void checkAcceptsAValidTokenWithoutUsingItUp() {
        String token = requestToken();
        String hash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(hash)).thenReturn(Optional.of(user));
        assertDoesNotThrow(() -> service.checkToken(token));
        assertEquals(hash, user.getPasswordResetTokenHash());
    }

    @Test
    void checkRejectsUsedAndExpiredTokens() {
        String used = requestToken();
        String usedHash = user.getPasswordResetTokenHash();
        when(users.findByPasswordResetTokenHash(usedHash)).thenAnswer(invocation ->
                usedHash.equals(user.getPasswordResetTokenHash()) ? Optional.of(user) : Optional.empty());
        service.resetPassword(used, "new-password");
        assertThrows(InvalidResetTokenException.class, () -> service.checkToken(used));

        reset(emails);
        String expired = requestToken();
        user.setPasswordResetExpiresAt(Instant.now().minusSeconds(1));
        when(users.findByPasswordResetTokenHash(user.getPasswordResetTokenHash())).thenReturn(Optional.of(user));
        assertThrows(InvalidResetTokenException.class, () -> service.checkToken(expired));
    }
}
