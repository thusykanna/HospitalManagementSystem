package com.qless.backend;

import static com.qless.backend.queue.TokenStatus.*;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.qless.backend.booking.api.AdmissionActor;
import com.qless.backend.booking.api.AppointmentCheckInPort;
import com.qless.backend.booking.api.WalkInAdmissionPort;
import com.qless.backend.queue.QueueTokenAllocator;
import com.qless.backend.queue.QueueTransitionService;
import com.qless.backend.queue.api.QueueAdmission.Request;
import com.qless.backend.queue.api.QueueAdmission.Token;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

// Workers each commit on their own connection. Use a dedicated test context
// and reset only the disposable queue tables between scenarios.
@SpringBootTest(properties = "spring.datasource.hikari.connection-timeout=10000")
@Import(BackendApplicationTests.DatabaseConfig.class)
@DirtiesContext
@Sql(scripts = {"/db/demo/catalog.sql", "/db/demo/session.sql", "/queue/reception.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql(statements = "TRUNCATE token_events, queue_tokens, doctor_queue_state")
class QueueTokenAllocatorTests {
    private static final UUID HOSPITAL = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID DOCTOR = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID SESSION = UUID.fromString("00000000-0000-4000-8000-000000000021");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-000000000022");
    private static final UUID STAFF = UUID.fromString("10000000-0000-4000-8000-000000000007");
    private static final Jwt PRINCIPAL = Jwt.withTokenValue("fixture").header("alg", "test")
            .subject(STAFF.toString()).build();
    private static final AdmissionActor ACTOR = new AdmissionActor(STAFF);
    private static final Instant ARRIVAL = Instant.parse("2026-01-01T09:00:00Z");
    private static final Request REQUEST = new Request(HOSPITAL, SESSION, "arrival-1");

    @Autowired QueueTokenAllocator allocator;
    @Autowired QueueTransitionService transitions;
    @Autowired JdbcTemplate jdbc;

    private static WalkInAdmissionPort.WalkInAdmissionResult walkIn(UUID id, UUID session, boolean replay) {
        return new WalkInAdmissionPort.WalkInAdmissionResult(id, HOSPITAL, DOCTOR, session, ARRIVAL, replay);
    }

    private static AppointmentCheckInPort.CheckInResult booked(UUID id, boolean replay) {
        return new AppointmentCheckInPort.CheckInResult(id, HOSPITAL, DOCTOR, SESSION, 12, ARRIVAL, replay);
    }

    @Test
    void sendsTrustedCommandsAndSharesOneSequenceAcrossSources() {
        var checkIns = mock(AppointmentCheckInPort.class);
        var walkIns = mock(WalkInAdmissionPort.class);
        var checkIn = new AppointmentCheckInPort.Command(ACTOR, HOSPITAL, SESSION, "booking", "arrival-1");
        var admission = new WalkInAdmissionPort.Command(ACTOR, HOSPITAL, SESSION, "arrival-2");
        when(checkIns.checkIn(checkIn)).thenReturn(booked(UUID.randomUUID(), false));
        when(walkIns.admit(admission)).thenReturn(walkIn(UUID.randomUUID(), SESSION, false));

        Token first = allocator.forAppointment(PRINCIPAL, REQUEST, "booking", checkIns);
        Token second = allocator.forWalkIn(PRINCIPAL, new Request(HOSPITAL, SESSION, "arrival-2"), walkIns);

        verify(checkIns).checkIn(checkIn);
        verify(walkIns).admit(admission);
        verifyNoMoreInteractions(checkIns, walkIns);
        assertEquals("Q-1", first.code());
        assertEquals("Q-2", second.code());
        assertNotEquals(first.tokenId(), second.tokenId());
        assertEquals(WAITING, first.status());
        assertEquals(WAITING, second.status());
        assertEquals(List.of("ONLINE/APPOINTMENT/12", "WALK_IN/WALK_IN/-"), jdbc.queryForList("""
                SELECT source || '/' || lane || '/' || coalesce(appointment_number::text, '-')
                FROM queue_tokens ORDER BY token_number
                """, String.class));
        assertEquals(2, jdbc.queryForObject("""
                SELECT count(*) FROM token_events WHERE actor_id = ? AND occurred_at = ?
                AND from_status IS NULL AND to_status = 'WAITING'
                """, Integer.class, STAFF, java.sql.Timestamp.from(ARRIVAL)));
    }

    @Test
    void bookedRetryWithDifferentKeyReturnsCurrentStateWithoutAnotherEvent() {
        UUID id = UUID.randomUUID();
        Token first = allocator.forAppointment(PRINCIPAL, REQUEST, "booking", c -> booked(id, false));
        transitions.transition(PRINCIPAL, HOSPITAL, SESSION, first.tokenId(), CALLED);
        var retry = new Request(HOSPITAL, SESSION, "other-key");
        Token existing = allocator.forAppointment(PRINCIPAL, retry, "booking", c -> booked(id, true));
        assertEquals(new Token(first.tokenId(), SESSION, "Q-1", CALLED), existing);
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM token_events", Integer.class));

        // A state change increments the queue version, never the token counter.
        Token next = allocator.forWalkIn(PRINCIPAL, new Request(HOSPITAL, SESSION, "next"),
                c -> walkIn(UUID.randomUUID(), SESSION, false));
        assertEquals("Q-2", next.code());
        var conflict = assertThrows(ResponseStatusException.class,
                () -> transitions.transition(PRINCIPAL, HOSPITAL, SESSION, next.tokenId(), CALLED));
        assertEquals(409, conflict.getStatusCode().value());
    }

    @Test
    void separateDoctorSessionsCanBothStartAtOne() {
        WalkInAdmissionPort port = c -> walkIn(UUID.randomUUID(), c.sessionId(), false);
        Token first = allocator.forWalkIn(PRINCIPAL, REQUEST, port);
        Token second = allocator.forWalkIn(PRINCIPAL, new Request(HOSPITAL, SECOND, "second"), port);
        assertEquals("Q-1", first.code());
        assertEquals(first.code(), second.code());
        assertNotEquals(first.tokenId(), second.tokenId());
        assertNotEquals(first.sessionId(), second.sessionId());
    }

    @Test
    void missingReplayAndWrongScopeNeverCreateTokens() {
        assertThrows(IllegalStateException.class, () -> allocator.forWalkIn(PRINCIPAL, REQUEST,
                c -> walkIn(UUID.randomUUID(), SESSION, true)));
        assertThrows(IllegalStateException.class, () -> allocator.forAppointment(PRINCIPAL, REQUEST,
                "booking", c -> booked(UUID.randomUUID(), true)));
        assertThrows(IllegalStateException.class, () -> allocator.forWalkIn(PRINCIPAL, REQUEST,
                c -> walkIn(UUID.randomUUID(), SECOND, false)));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM doctor_queue_state", Integer.class));
    }

    @Test
    void rejectsOutOfScopeRequestsBeforeCallingThePort() {
        var port = mock(WalkInAdmissionPort.class);
        var unsigned = assertThrows(ResponseStatusException.class,
                () -> allocator.forWalkIn(null, REQUEST, port));
        assertEquals(401, unsigned.getStatusCode().value());
        var denied = assertThrows(ResponseStatusException.class, () -> allocator.forWalkIn(PRINCIPAL,
                new Request(UUID.randomUUID(), SESSION, "other"), port));
        assertEquals(404, denied.getStatusCode().value());
        var missing = assertThrows(ResponseStatusException.class, () -> allocator.forWalkIn(PRINCIPAL,
                new Request(HOSPITAL, UUID.randomUUID(), "missing"), port));
        assertEquals(404, missing.getStatusCode().value());
        verifyNoInteractions(port);
    }

    @Test
    void aDeniedAdmissionDoesNotLeaveAnEmptyQueue() {
        var denied = new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        var failure = assertThrows(ResponseStatusException.class,
                () -> allocator.forWalkIn(PRINCIPAL, REQUEST, command -> { throw denied; }));
        assertSame(denied, failure);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM doctor_queue_state", Integer.class));
    }

    @Test
    void tokenCodeCannotBeReassignedAfterIssue() {
        Token token = allocator.forWalkIn(PRINCIPAL, REQUEST, c -> walkIn(UUID.randomUUID(), SESSION, false));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE queue_tokens SET token_number = 99 WHERE id = ?", token.tokenId()));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT token_number FROM queue_tokens WHERE id = ?", Long.class, token.tokenId()));
    }

    @Test
    void failedTokenInsertRollsBackTheCounterAndPortWork() {
        // Reuse an existing arrival under another session to force a database
        // uniqueness failure after the BEFORE INSERT counter update.
        UUID id = UUID.randomUUID();
        allocator.forWalkIn(PRINCIPAL, REQUEST, c -> walkIn(id, SESSION, false));
        var second = new Request(HOSPITAL, SECOND, "other");
        assertThrows(DataIntegrityViolationException.class, () -> allocator.forWalkIn(PRINCIPAL, second, c -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(1, jdbc.update("UPDATE doctor_queue_state SET version = 10 WHERE session_id = ?", SECOND));
            return walkIn(id, SECOND, false);
        }));
        assertEquals(0, jdbc.queryForObject(
                "SELECT count(*) FROM doctor_queue_state WHERE session_id = ?", Integer.class, SECOND));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM token_events", Integer.class));
        assertEquals("Q-1", allocator.forWalkIn(PRINCIPAL, second,
                c -> walkIn(UUID.randomUUID(), SECOND, false)).code());
    }

    @Test
    void simultaneousFirstArrivalsReceiveDistinctIdsAndCodes() throws Exception {
        List<Token> tokens = race(i -> allocator.forWalkIn(PRINCIPAL,
                new Request(HOSPITAL, SESSION, "arrival-" + i), c -> walkIn(UUID.randomUUID(), SESSION, false)));
        assertEquals(4, tokens.stream().map(Token::tokenId).distinct().count());
        assertEquals(Set.of("Q-1", "Q-2", "Q-3", "Q-4"),
                tokens.stream().map(Token::code).collect(Collectors.toSet()));
        assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM token_events", Integer.class));
    }

    @Test
    void concurrentRetriesOfOneArrivalProduceOneToken() throws Exception {
        UUID id = UUID.randomUUID();
        var admitted = new AtomicBoolean();
        List<Token> tokens = race(i -> allocator.forWalkIn(PRINCIPAL, REQUEST,
                c -> walkIn(id, SESSION, admitted.getAndSet(true))));
        assertEquals(1, tokens.stream().distinct().count());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM token_events", Integer.class));
        assertEquals(1L, jdbc.queryForObject("SELECT last_token_number FROM doctor_queue_state", Long.class));
    }

    private List<Token> race(IntFunction<Token> operation) throws Exception {
        var start = new CyclicBarrier(4);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var futures = new ArrayList<Future<Token>>();
            for (int i = 0; i < 4; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    start.await(10, SECONDS);
                    return operation.apply(index);
                }));
            }
            var results = new ArrayList<Token>();
            for (var future : futures) {
                results.add(future.get(20, SECONDS));
            }
            return results;
        }
    }
}
