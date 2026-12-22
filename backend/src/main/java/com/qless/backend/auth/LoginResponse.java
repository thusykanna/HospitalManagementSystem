package com.qless.backend.auth;

import java.time.Instant;

public record LoginResponse(
        String accessToken,
        Instant expiresAt,
        UserResponse user
) {
    @Override
    public String toString() {
        return "LoginResponse[redacted]";
    }
}