package com.hunterexam.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * A password reset token to check, sent in the body so it stays out of URLs
 * and access logs.
 */
public record ResetTokenRequest(@NotBlank(message = "Reset token is required") String token) {
}
