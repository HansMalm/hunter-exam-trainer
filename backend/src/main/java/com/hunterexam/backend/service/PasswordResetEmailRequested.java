package com.hunterexam.backend.service;

/**
 * Published when a password reset token has been created and its email should
 * be sent. {@link PasswordResetEmailSender} sends it in the background once the
 * token is saved.
 *
 * @param userId         id of the user the token belongs to
 * @param email          address the email goes to
 * @param token          the reset token in plain text, for the link in the email
 * @param requestedEmail address as the client submitted it, for giving its limit slot back
 */
public record PasswordResetEmailRequested(Long userId, String email, String token, String requestedEmail) {

    /** Leaves out the addresses and the token, so they never end up in a log by accident. */
    @Override
    public String toString() {
        return "PasswordResetEmailRequested[userId=" + userId + "]";
    }
}
