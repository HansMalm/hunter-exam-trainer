package com.hunterexam.backend.exception;

/**
 * A password reset token is unknown, expired or already used. A 400 with a
 * code, so the frontend can show its own text and tell it apart from other
 * 400s on the reset page (e.g. a too short password).
 * <p>
 * Extends {@link IllegalArgumentException}, as the reset errors were before.
 */
public class InvalidResetTokenException extends IllegalArgumentException {

    public static final String CODE = "INVALID_RESET_TOKEN";

    public InvalidResetTokenException() {
        super("Reset link is invalid, expired, or already used. Please request a new reset link.");
    }
}
