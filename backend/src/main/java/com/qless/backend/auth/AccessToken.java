package com.qless.backend.auth;

import java.time.Instant;

public record AccessToken(
        String accessToken,
        Instant expiresAt
) {
    @Override
    public String toString() {
        return "AccessToken[redacted]";
    }
}