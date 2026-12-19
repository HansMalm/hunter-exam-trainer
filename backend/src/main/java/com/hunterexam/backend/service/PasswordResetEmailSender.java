package com.hunterexam.backend.service;

import com.hunterexam.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends password reset emails in the background, so the forgot-password request
 * answers in about the same time whether or not an email goes out.
 * <p>
 * The email is sent only after the request's transaction has committed, so the
 * token is already saved. If sending fails, nothing was sent: both limit slots
 * are given back so the user can try again right away, and the token is cleared
 * unless a newer request has replaced it in the meantime.
 */
@Component
public class PasswordResetEmailSender {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetEmailSender.class);

    private final PasswordResetEmailService emailService;
    private final UserRepository userRepository;
    private final PasswordResetRateLimiter rateLimiter;
    private final PasswordResetEmailBudget emailBudget;

    public PasswordResetEmailSender(PasswordResetEmailService emailService, UserRepository userRepository,
            PasswordResetRateLimiter rateLimiter, PasswordResetEmailBudget emailBudget) {
        this.emailService = emailService;
        this.userRepository = userRepository;
        this.rateLimiter = rateLimiter;
        this.emailBudget = emailBudget;
    }

    /**
     * Sends the reset email for a saved token.
     *
     * @param event the address and token to send
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmailRequested(PasswordResetEmailRequested event) {
        try {
            emailService.sendPasswordReset(event.email(), event.token());
        } catch (MailException ex) {
            rateLimiter.release(event.requestedEmail());
            emailBudget.release();
            userRepository.clearPasswordResetToken(event.userId(), PasswordResetService.hashToken(event.token()));
            // SMTP failures must not reveal account existence or sensitive mail contents.
            log.warn("Password reset email delivery failed; check SMTP configuration and availability.");
        }
    }
}
