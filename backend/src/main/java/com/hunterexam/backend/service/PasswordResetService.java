package com.hunterexam.backend.service;

import com.hunterexam.backend.dto.AdminResetLinkResponse;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.InvalidResetTokenException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class PasswordResetService {

    private final SecureRandom random = new SecureRandom();
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetEmailService emailService;
    private final PasswordResetRateLimiter rateLimiter;
    private final PasswordResetEmailBudget emailBudget;
    private final ApplicationEventPublisher eventPublisher;

    public PasswordResetService(UserRepository userRepository, PasswordEncoder passwordEncoder,
            PasswordResetEmailService emailService, PasswordResetRateLimiter rateLimiter,
            PasswordResetEmailBudget emailBudget, ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.rateLimiter = rateLimiter;
        this.emailBudget = emailBudget;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Handles a forgot-password request. Within the limits, creates and saves a reset
     * token for an eligible account and publishes {@link PasswordResetEmailRequested};
     * {@link PasswordResetEmailSender} sends the email in the background after the commit.
     * Returns the same way in every case, so the caller can't tell what happened.
     *
     * @param email address as submitted by the client
     */
    @Transactional
    public void requestReset(String email) {
        // A refused request returns like an allowed one, so the answer never reveals a
        // recent request. Refused before any account lookup, token generation or email.
        if (!rateLimiter.tryAcquire(email)) {
            return;
        }
        userRepository.findByEmailForPasswordReset(email)
                .filter(this::canResetPassword)
                .ifPresent(user -> sendResetEmail(user, email));
    }

    private void sendResetEmail(User user, String requestedEmail) {
        if (!emailBudget.tryAcquire()) {
            // No email goes out, so the address keeps its slot for a later try.
            rateLimiter.release(requestedEmail);
            return;
        }
        String token = issueToken(user);
        userRepository.save(user);
        // PasswordResetEmailSender sends the email in the background once this transaction has
        // committed, so the answer never waits for the mail server.
        eventPublisher.publishEvent(
                new PasswordResetEmailRequested(user.getId(), user.getEmail(), token, requestedEmail));
    }

    /**
     * Creates a one-time reset link for an administrator to hand over when the
     * reset email does not reach the user. The link works exactly like the
     * emailed one and replaces any link the user already has.
     *
     * @param userId id of the user who needs a new password
     * @return the link and when it expires
     * @throws NotFoundException        if no user has this id
     * @throws IllegalArgumentException if the account has no password login
     */
    @Transactional
    public AdminResetLinkResponse createAdminResetLink(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (!canResetPassword(user)) {
            throw new IllegalArgumentException("This account does not use password login.");
        }
        String token = issueToken(user);
        userRepository.save(user);
        return new AdminResetLinkResponse(emailService.resetLink(token), user.getPasswordResetExpiresAt());
    }

    /**
     * Checks a reset token without using it up, so the reset page can tell the
     * user at once that a link no longer works.
     *
     * @throws InvalidResetTokenException if the token is unknown, expired or used
     */
    @Transactional
    public void checkToken(String token) {
        findUserForToken(token);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = findUserForToken(token);
        user.setPassword(passwordEncoder.encode(newPassword));
        clearToken(user);
        // The row lock and transaction cover both password update and token consumption.
        userRepository.save(user);
    }

    /**
     * Gives the user a new random token, stores only its hash and an expiry
     * 30 minutes ahead, and returns the token itself. Replacing these fields
     * invalidates any previous outstanding link.
     */
    private String issueToken(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setPasswordResetTokenHash(hashToken(token));
        user.setPasswordResetExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
        return token;
    }

    /** The user a valid token belongs to; throws if the token is unknown, expired or used. */
    private User findUserForToken(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw invalidToken();
        }
        User user = userRepository.findByPasswordResetTokenHash(hashToken(token))
                .orElseThrow(this::invalidToken);
        if (!canResetPassword(user) || !hashToken(token).equals(user.getPasswordResetTokenHash())
                || user.getPasswordResetExpiresAt() == null
                || !user.getPasswordResetExpiresAt().isAfter(Instant.now())) {
            throw invalidToken();
        }
        return user;
    }

    private boolean canResetPassword(User user) {
        return user.isPasswordLoginEnabled();
    }

    private void clearToken(User user) {
        user.setPasswordResetTokenHash(null);
        user.setPasswordResetExpiresAt(null);
    }

    private InvalidResetTokenException invalidToken() {
        return new InvalidResetTokenException();
    }

    static String hashToken(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
