package com.qless.backend;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
@Sql({"/db/demo/catalog.sql", "/db/demo/session.sql"})
class AppointmentTests {
    private static final UUID SESSION = UUID.fromString("00000000-0000-4000-8000-000000000021");
    private static final String INSERT = """
            INSERT INTO appointments (id, patient_id, session_id, booking_code, idempotency_key)
            VALUES (gen_random_uuid(), ?, ?, gen_random_uuid()::text, ?)
            """;
    @Autowired JdbcTemplate jdbc;
    UUID patient;

    @BeforeEach
    void setup() {
        patient = newPatient();
    }

    UUID newPatient() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,password_hash,display_name) VALUES (?,?,'unused','Test')",
                id, id + "@example.test");
        jdbc.update("INSERT INTO patient_accounts(user_id) VALUES (?)", id);
        return id;
    }

    int book(String key) {
        return jdbc.queryForObject(INSERT + " RETURNING appointment_number", Integer.class, patient, SESSION, key);
    }

    void counts(int consumed, int next) {
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM doctor_sessions WHERE id = ? AND online_consumed = ?
                AND next_number = ? AND walk_in_consumed = 0
                """, Integer.class, SESSION, consumed, next));
    }

    @Test
    void cancellationReleasesOnceAndPreservesNumber() {
        assertEquals(1, book("one"));
        assertEquals("CONFIRMED/NOT_REQUIRED", jdbc.queryForObject(
                "SELECT booking_status || '/' || payment_status FROM appointments", String.class));
        counts(1, 2);
        for (int i = 0; i < 2; i++) {
            jdbc.update("UPDATE appointments SET booking_status='CANCELLED'");
            counts(0, 2);
        }
        assertEquals(2, book("two"));
        counts(1, 3);
        assertEquals(1, jdbc.queryForObject(
                "SELECT appointment_number FROM appointments WHERE booking_status='CANCELLED'", Integer.class));
    }

    @Test
    void expiryAndLatePaymentDoNotReclaimPlaceOrChangeSnapshot() {
        jdbc.update("UPDATE doctor_sessions SET fee_amount=500");
        book("paid");
        jdbc.update("UPDATE doctor_sessions SET fee_amount=700");
        assertTrue(jdbc.queryForObject("""
                SELECT booking_status='PENDING_PAYMENT' AND payment_status='PENDING'
                    AND fee_amount=500 AND currency='LKR' AND hold_expires_at-created_at=interval '15 minutes'
                FROM appointments
                """, Boolean.class));
        counts(1, 2);
        jdbc.update("UPDATE appointments SET booking_status='EXPIRED'");
        jdbc.update("UPDATE appointments SET payment_status='PAID', reconciliation_required=true");
        counts(0, 2);
        assertEquals(2, book("next"));
    }

    @Test
    void duplicateKeyCannotConsumeCapacityAndIsScopedToPatient() {
        book("same");
        assertEquals(0, jdbc.update(INSERT + " ON CONFLICT (patient_id,idempotency_key) DO NOTHING",
                patient, SESSION, "same"));
        counts(1, 2);
        patient = newPatient();
        assertEquals(2, book("same"));
        counts(2, 3);
    }

    @Test
    void numberingRestartsPerSession() {
        book("first");
        UUID other = jdbc.queryForObject("""
                INSERT INTO doctor_sessions (id,hospital_id,department_id,doctor_id,session_date,
                    start_time,end_time,time_zone,total_capacity,online_capacity,walk_in_capacity,
                    fee_amount,currency,check_in_opens_at,check_in_cutoff_at,state)
                SELECT gen_random_uuid(),hospital_id,department_id,doctor_id,session_date+1,
                    start_time,end_time,time_zone,total_capacity,online_capacity,walk_in_capacity,
                    fee_amount,currency,check_in_opens_at+interval '24 hours',check_in_cutoff_at+interval '24 hours',state
                FROM doctor_sessions RETURNING id
                """, UUID.class);
        assertEquals(1, jdbc.queryForObject(INSERT + " RETURNING appointment_number",
                Integer.class, patient, other, "second"));
        counts(1, 2);
    }

    @Test
    void checkInDoesNotConsumeAnotherPlace() {
        jdbc.update("UPDATE doctor_sessions SET online_capacity=1");
        book("one");
        jdbc.update("UPDATE appointments SET booking_status='CHECKED_IN', checked_in_at=created_at");
        counts(1, 2);
        assertThrows(DataIntegrityViolationException.class, () -> book("two"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "DELETE FROM appointments",
        "UPDATE appointments SET appointment_number=7",
        "UPDATE appointments SET idempotency_key='changed'",
        "UPDATE appointments SET booking_status='UNKNOWN'",
        "UPDATE appointments SET payment_status='UNKNOWN'",
        "UPDATE appointments SET booking_status='CHECKED_IN'",
        "UPDATE appointments SET fee_amount=1",
        "UPDATE appointments SET booking_status='EXPIRED'"
    })
    void rejectsInvalidHistory(String sql) {
        book("one");
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(sql));
    }
}
