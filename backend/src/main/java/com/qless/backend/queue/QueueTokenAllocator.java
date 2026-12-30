package com.qless.backend.queue;

import com.qless.backend.auth.HospitalAccessService;
import com.qless.backend.auth.Role;
import com.qless.backend.booking.api.AdmissionActor;
import com.qless.backend.booking.api.AppointmentCheckInPort;
import com.qless.backend.booking.api.WalkInAdmissionPort;
import com.qless.backend.queue.api.QueueAdmission.Request;
import com.qless.backend.queue.api.QueueAdmission.Token;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Internal allocation boundary. The caller supplies a booking port, allowing
 * tests to use mocks while the real admission implementations are pending.
 */
@Service
@Transactional
public class QueueTokenAllocator {
    private final JdbcTemplate jdbc;
    private final HospitalAccessService access;

    public QueueTokenAllocator(JdbcTemplate jdbc, HospitalAccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    public Token forAppointment(Jwt principal, Request request, String bookingCode,
            AppointmentCheckInPort port) {
        if (bookingCode == null || bookingCode.isBlank()) {
            throw new IllegalArgumentException("Booking code is required.");
        }
        var queue = lockQueue(principal, request);
        var result = port.checkIn(new AppointmentCheckInPort.Command(queue.actor(),
                request.hospitalId(), request.sessionId(), bookingCode, request.operationKey()));
        queue.verifyScope(result.hospitalId(), result.sessionId(), result.doctorId());
        if (result.appointmentNumber() <= 0) {
            throw new IllegalStateException("Invalid appointment number.");
        }
        return allocate(queue, result.source(), result.appointmentId(), result.appointmentNumber(),
                result.checkedInAt(), result.alreadyCheckedIn());
    }

    public Token forWalkIn(Jwt principal, Request request, WalkInAdmissionPort port) {
        var queue = lockQueue(principal, request);
        var result = port.admit(new WalkInAdmissionPort.Command(queue.actor(),
                request.hospitalId(), request.sessionId(), request.operationKey()));
        queue.verifyScope(result.hospitalId(), result.sessionId(), result.doctorId());
        return allocate(queue, result.source(), result.admissionId(), null,
                result.admittedAt(), result.alreadyAdmitted());
    }

    private LockedQueue lockQueue(Jwt principal, Request request) {
        access.requireRole(principal, request.hospitalId(), Role.RECEPTIONIST);
        var actor = new AdmissionActor(UUID.fromString(principal.getSubject()));

        // A session can receive its first two arrivals concurrently. Initialize
        // the row once, then lock it before calling either MANDATORY port.
        jdbc.update("""
                INSERT INTO doctor_queue_state (session_id)
                SELECT id FROM doctor_sessions WHERE hospital_id = ? AND id = ?
                ON CONFLICT (session_id) DO NOTHING
                """, request.hospitalId(), request.sessionId());
        UUID doctor = jdbc.query("""
                SELECT s.doctor_id FROM doctor_queue_state q
                JOIN doctor_sessions s ON s.id = q.session_id
                WHERE s.hospital_id = ? AND s.id = ?
                FOR UPDATE OF q
                """, (rs, row) -> rs.getObject(1, UUID.class), request.hospitalId(), request.sessionId())
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new LockedQueue(request.hospitalId(), request.sessionId(), doctor, actor);
    }

    private Token allocate(LockedQueue queue, String source, UUID arrivalId, Integer appointmentNumber,
            Instant arrivalTime, boolean replay) {
        if (arrivalId == null || arrivalTime == null) {
            throw new IllegalStateException("Missing arrival information.");
        }
        var existing = jdbc.query("""
                SELECT id, session_id, token_number, status FROM queue_tokens
                WHERE session_id = ? AND source = ? AND arrival_id = ?
                """, this::readToken, queue.sessionId(), source, arrivalId);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        if (replay) {
            throw new IllegalStateException("Previous admission has no queue token.");
        }

        // V8 assigns the number and V6 records WAITING, both in this transaction.
        return jdbc.queryForObject("""
                INSERT INTO queue_tokens (id, session_id, source, lane, arrival_id,
                                          appointment_number, changed_by, changed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id, session_id, token_number, status
                """, this::readToken, UUID.randomUUID(), queue.sessionId(), source,
                appointmentNumber == null ? "WALK_IN" : "APPOINTMENT", arrivalId, appointmentNumber,
                queue.actor().userId(), arrivalTime.atOffset(ZoneOffset.UTC));
    }

    private Token readToken(ResultSet rs, int row) throws SQLException {
        return new Token(rs.getObject("id", UUID.class), rs.getObject("session_id", UUID.class),
                "Q-" + rs.getLong("token_number"), TokenStatus.valueOf(rs.getString("status")));
    }

    private record LockedQueue(UUID hospitalId, UUID sessionId, UUID doctorId, AdmissionActor actor) {
        void verifyScope(UUID hospital, UUID session, UUID doctor) {
            if (!hospitalId.equals(hospital) || !sessionId.equals(session) || !doctorId.equals(doctor)) {
                throw new IllegalStateException("Arrival does not match the locked queue.");
            }
        }
    }
}
