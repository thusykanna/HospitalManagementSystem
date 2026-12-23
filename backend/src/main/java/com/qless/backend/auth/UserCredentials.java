package com.qless.backend.auth;

import java.util.UUID;

public record UserCredentials(
        UUID userId,
        String email,
        String passwordHash,
        boolean enabled
) {
    @Override
    public String toString() {
        return "UserCredentials[redacted]";
    }
}