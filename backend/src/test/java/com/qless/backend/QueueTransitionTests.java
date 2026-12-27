package com.qless.backend;

import static com.qless.backend.queue.TokenStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.qless.backend.common.ApiExceptionHandler;
import com.qless.backend.queue.QueueTransitionService;
import com.qless.backend.queue.TokenStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
@Sql({"/db/demo/catalog.sql", "/db/demo/session.sql", "/queue/fixture.sql"})
class QueueTransitionTests {
    private static final UUID HOSPITAL = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID SESSION = UUID.fromString("00000000-0000-4000-8000-000000000021");
    private static final UUID FIRST = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("20000000-0000-4000-8000-000000000002");
    private static final Jwt RECEPTION = actor("10000000-0000-4000-8000-000000000001");
    private static final Jwt DOCTOR = actor("10000000-0000-4000-8000-000000000002");

    @Autowired QueueTransitionService queue;
    @Autowired JdbcTemplate jdbc;

    private static Jwt actor(String id) {
        return Jwt.withTokenValue("fixture").header("alg", "test").subject(id).build();
    }

    private void change(Jwt actor, UUID token, TokenStatus next) {
        queue.transition(actor, HOSPITAL, SESSION, token, next);
    }

    private List<String> history(UUID token) {
        return jdbc.queryForList("""
                SELECT coalesce(from_status, 'NEW') || ' -> ' || to_status
                FROM token_events WHERE token_id = ? ORDER BY id
                """, String.class, token);
    }

    private long version() {
        return jdbc.queryForObject("SELECT version FROM doctor_queue_state WHERE session_id = ?",
                Long.class, SESSION);
    }

    private void assertStatus(int status, Runnable action) {
        var error = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(status, error.getStatusCode().value());
    }

    @Test
    void recordsEachChangeInOrderWithActorAndTimestamp() {
        change(RECEPTION, FIRST, CALLED);
        change(DOCTOR, FIRST, SERVING);
        change(DOCTOR, FIRST, COMPLETED);
        assertEquals(List.of("NEW -> WAITING", "WAITING -> CALLED", "CALLED -> SERVING",
                "SERVING -> COMPLETED"), history(FIRST));
        assertEquals(List.of(RECEPTION.getSubject(), RECEPTION.getSubject(),
                DOCTOR.getSubject(), DOCTOR.getSubject()), jdbc.queryForList(
                "SELECT actor_id::text FROM token_events WHERE token_id = ? ORDER BY id", String.class, FIRST));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM token_events e JOIN queue_tokens t ON t.id = e.token_id
                WHERE t.id = ? AND e.occurred_at = t.changed_at AND e.to_status = t.status
                  AND e.actor_id = t.changed_by AND t.status = 'COMPLETED'
                """, Integer.class, FIRST));
        assertEquals(5, version()); // Two initial tokens and three changes.
    }

    @Test
    void missedCallFreesTheActivePositionWithoutChangingSessionCapacity() {
        change(DOCTOR, FIRST, CALLED);
        change(DOCTOR, FIRST, NO_SHOW);
        change(RECEPTION, SECOND, CALLED);
        assertEquals(List.of("NEW -> WAITING", "WAITING -> CALLED", "CALLED -> NO_SHOW"), history(FIRST));
        assertEquals(List.of("NEW -> WAITING", "WAITING -> CALLED"), history(SECOND));
        assertEquals(0, jdbc.queryForObject("""
                SELECT online_consumed + walk_in_consumed FROM doctor_sessions WHERE id = ?
                """, Integer.class, SESSION));
    }

    // Exercise the real service and MVC exception mapping without publishing
    // a production token-action endpoint or changing the security chain.
    @RestController
    class ConflictProbe {
        @PostMapping("/test/invalid-transition")
        void skipCall() {
            change(DOCTOR, FIRST, SERVING);
        }
    }

    @Test
    void invalidMoveReturns409WithoutChangingTheTokenOrAudit() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new ConflictProbe())
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(post("/test/invalid-transition"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
        assertEquals("WAITING", jdbc.queryForObject(
                "SELECT status FROM queue_tokens WHERE id = ?", String.class, FIRST));
        assertEquals(List.of("NEW -> WAITING"), history(FIRST));
        assertEquals(2, version());
    }

    @Test
    void cannotCallAnotherTokenWhileOneIsActive() {
        change(RECEPTION, FIRST, CALLED);
        change(DOCTOR, FIRST, SERVING);
        assertStatus(409, () -> change(RECEPTION, SECOND, CALLED));
        assertEquals(List.of("NEW -> WAITING"), history(SECOND));
        assertEquals(4, version());
    }

    @Test
    void rejectsUnauthenticatedOrUnauthorizedActions() {
        assertStatus(401, () -> change(null, FIRST, CALLED));
        assertStatus(403, () -> change(RECEPTION, FIRST, SERVING));
        assertStatus(404, () -> queue.transition(DOCTOR, OTHER, SESSION, FIRST, CALLED));
        assertStatus(404, () -> queue.transition(DOCTOR, HOSPITAL, OTHER, FIRST, CALLED));
        assertStatus(404, () -> change(DOCTOR, OTHER, CALLED));
        assertEquals(2, version());
    }

    @Test
    void doctorMustBeAssignedToThisSession() {
        jdbc.update("UPDATE hospital_memberships SET doctor_id = ? WHERE user_id = ?",
                UUID.fromString("00000000-0000-4000-8000-000000000004"), UUID.fromString(DOCTOR.getSubject()));
        assertStatus(404, () -> change(DOCTOR, FIRST, CALLED));
        assertEquals(2, version());
    }

    @Test
    void databaseRejectsTwoActiveTokensEvenForDirectWrites() {
        change(DOCTOR, FIRST, CALLED);
        assertThrows(DuplicateKeyException.class, () -> jdbc.update(
                "UPDATE queue_tokens SET status = 'CALLED' WHERE id = ?", SECOND));
    }

    @Test
    void databaseRejectsSkippedStepsEvenForDirectWrites() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE queue_tokens SET status = 'COMPLETED' WHERE id = ?", FIRST));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "UPDATE token_events SET occurred_at = now() WHERE token_id = ?",
        "DELETE FROM token_events WHERE token_id = ?",
        "UPDATE queue_tokens SET session_id = gen_random_uuid() WHERE id = ?"
    })
    void cannotRewriteHistory(String sql) {
        var error = assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(sql, FIRST));
        assertTrue(error.getMostSpecificCause().getMessage().contains("Queue history cannot be rewritten"));
    }

    @Test
    void repeatedCallDoesNotAppendAnEvent() {
        change(RECEPTION, FIRST, CALLED);
        assertStatus(409, () -> change(RECEPTION, FIRST, CALLED));
        assertEquals(List.of("NEW -> WAITING", "WAITING -> CALLED"), history(FIRST));
        assertEquals(3, version());
    }

    @Test
    void outerRollbackRemovesTokensAndEventsTogether() {
        change(DOCTOR, FIRST, CALLED);
        assertEquals(2, history(FIRST).size());
        TestTransaction.flagForRollback();
        TestTransaction.end();
        assertTrue(history(FIRST).isEmpty());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM queue_tokens WHERE id = ?", Integer.class, FIRST));
    }
}
