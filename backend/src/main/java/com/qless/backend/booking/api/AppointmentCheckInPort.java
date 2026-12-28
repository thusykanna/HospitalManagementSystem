package com.qless.backend.booking.api;

import java.time.Instant;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Caller holds the queue lock. Use the trusted actor, never a request-supplied user ID. */
public interface AppointmentCheckInPort {
    /** Repeated check-in returns the original arrival without consuming a second place. */
    @Transactional(propagation = Propagation.MANDATORY)
    CheckInResult checkIn(Command command);

    record Command(AdmissionActor actor, UUID hospitalId, UUID sessionId,
                   String bookingCode, String operationKey) {
        @Override public String toString() {
            return "CheckInCommand[redacted]";
        }
    }

    record CheckInResult(UUID appointmentId, UUID hospitalId, UUID doctorId, UUID sessionId,
                         int appointmentNumber, Instant checkedInAt, boolean alreadyCheckedIn) {
        public String source() { return "ONLINE"; }
    }
}
