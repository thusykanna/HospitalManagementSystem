package com.qless.backend.queue;

import com.qless.backend.auth.CurrentUserService;
import com.qless.backend.auth.Role;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class QueueTransitionService {
    private final JdbcTemplate jdbc;
    private final CurrentUserService users;
    private final Clock clock;

    public QueueTransitionService(JdbcTemplate jdbc, CurrentUserService users, Clock clock) {
        this.jdbc = jdbc;
        this.users = users;
        this.clock = clock;
    }

    // Internal operation for an already selected token. The caller supplies the
    // verified principal, never an actor ID from a request body.
    @Transactional
    public void transition(Jwt principal, UUID hospitalId, UUID sessionId,
            UUID tokenId, TokenStatus next) {
        if (principal == null || principal.getSubject() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        var user = users.getCurrentUser(principal.getSubject());
        var membership = user.hospitalMemberships().stream()
                .filter(m -> m.hospitalId().equals(hospitalId))
                .findFirst().orElseThrow(QueueTransitionService::notFound);

        boolean mayCall = next == TokenStatus.CALLED
                && membership.roles().contains(Role.RECEPTIONIST.name());
        if (!mayCall && !membership.roles().contains(Role.DOCTOR.name())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        // Take the session's queue lock first. Read token status only after
        // acquiring it, so a competing writer's committed changes are visible.
        UUID doctor = jdbc.query("""
                SELECT s.doctor_id FROM doctor_queue_state q
                JOIN doctor_sessions s ON s.id = q.session_id
                WHERE q.session_id = ? AND s.hospital_id = ?
                FOR UPDATE OF q
                """, (rs, row) -> rs.getObject(1, UUID.class), sessionId, hospitalId)
                .stream().findFirst().orElseThrow(QueueTransitionService::notFound);
        if (!mayCall && !doctor.equals(membership.doctorId())) {
            throw notFound();
        }

        TokenStatus current = jdbc.query("""
                SELECT status FROM queue_tokens WHERE session_id = ? AND id = ? FOR UPDATE
                """, (rs, row) -> TokenStatus.valueOf(rs.getString(1)), sessionId, tokenId)
                .stream().findFirst().orElseThrow(QueueTransitionService::notFound);
        if (!current.canTransitionTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid queue token transition.");
        }
        if (next == TokenStatus.CALLED && hasActiveToken(sessionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The session already has an active token.");
        }

        // The V6 trigger appends the event and advances the session version.
        jdbc.update("""
                UPDATE queue_tokens SET status = ?, changed_by = ?, changed_at = ?
                WHERE session_id = ? AND id = ?
                """, next.name(), user.userId(), OffsetDateTime.now(clock), sessionId, tokenId);
    }

    private boolean hasActiveToken(UUID sessionId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM queue_tokens
                    WHERE session_id = ? AND status IN ('CALLED', 'SERVING'))
                """, Boolean.class, sessionId));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
