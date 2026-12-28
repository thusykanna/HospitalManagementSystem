package com.qless.backend.booking.api;

import java.util.Objects;
import java.util.UUID;

/** Identity from trusted authentication. Implementations revalidate hospital access. */
public record AdmissionActor(UUID userId) {
    public AdmissionActor {
        Objects.requireNonNull(userId);
    }
}
