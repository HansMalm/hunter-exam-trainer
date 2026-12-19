package com.hunterexam.backend.dto;

import java.time.Instant;

/**
 * A one-time password reset link that an administrator passes on to a user.
 *
 * @param link      the reset page address with the token
 * @param expiresAt when the link stops working
 */
public record AdminResetLinkResponse(String link, Instant expiresAt) {
}
