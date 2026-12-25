package com.qless.backend.session;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record SessionAvailabilityDto(
        UUID sessionId, UUID hospitalId, UUID doctorId, LocalDate date,
        @JsonFormat(pattern = "HH:mm:ss") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm:ss") LocalTime endTime,
        String timeZone, int totalCapacity, int onlineCapacity, int walkInCapacity,
        int onlineRemaining, int walkInRemaining, Fee fee,
        Instant checkInOpensAt, Instant checkInCutoffAt, String state) {

    public record Fee(String amount, String currency) {}
}
