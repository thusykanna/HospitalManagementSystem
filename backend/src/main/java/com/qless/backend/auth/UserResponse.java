package com.qless.backend.auth;

import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID userId,
        List<String> roles,
        List<HospitalMembership> hospitalMemberships
) {
    public record HospitalMembership(
            UUID hospitalId,
            List<String> roles,
            UUID doctorId
    ) {
    }
}