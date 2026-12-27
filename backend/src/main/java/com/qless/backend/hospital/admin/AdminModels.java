package com.qless.backend.hospital.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class AdminModels {
    record Department(@NotBlank @Size(max = 100) String name) {}
    record Assignment(@NotNull UUID departmentId, @NotNull UUID doctorId) {}
    record Fee(@NotNull @Pattern(regexp = "[0-9]{1,10}([.][0-9]{1,2})?") String amount,
               @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {}
    enum State { DRAFT, OPEN, CLOSED }

    record SessionInput(@NotNull UUID departmentId, @NotNull UUID doctorId,
                        @NotNull LocalDate date, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
                        @NotNull Integer totalCapacity, @NotNull Integer onlineCapacity,
                        @NotNull Integer walkInCapacity, @NotNull @Valid Fee fee,
                        @NotNull Instant checkInOpensAt, @NotNull Instant checkInCutoffAt,
                        @NotNull State state) {}

    record SessionView(UUID sessionId, UUID hospitalId, String timeZone, SessionInput configuration,
                       int onlineConsumed, int walkInConsumed, int nextNumber) {
        boolean hasHistory() {
            return onlineConsumed > 0 || walkInConsumed > 0 || nextNumber > 1;
        }
    }

    static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    static void requireFound(int rows) {
        if (rows == 0) throw missing();
    }
}
