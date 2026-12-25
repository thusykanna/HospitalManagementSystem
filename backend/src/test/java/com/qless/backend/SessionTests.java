package com.qless.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
@Sql({"/db/demo/catalog.sql", "/db/demo/session.sql", "/db/demo/session.sql"})
class SessionTests {
    private static final String PATH = "/api/public/hospitals/{hospital}/doctors/{doctor}/sessions";
    private static final String HOSPITAL = "00000000-0000-4000-8000-000000000001";
    private static final String DOCTOR = "00000000-0000-4000-8000-000000000002";
    private static final String OTHER = "00000000-0000-4000-8000-000000000003";
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    private String date;

    @BeforeEach
    void demoDate() {
        date = jdbc.queryForObject("SELECT session_date FROM doctor_sessions", LocalDate.class).toString();
    }

    @Test
    void anonymousAvailabilityExposesOnlyPublicFields() throws Exception {
        assertEquals(1, jdbc.queryForObject("SELECT next_number FROM doctor_sessions", Integer.class));
        jdbc.update("UPDATE doctor_sessions SET online_consumed = 14, walk_in_consumed = 2");
        mvc.perform(get(PATH, HOSPITAL, DOCTOR).param("date", date))
                .andExpect(status().isOk()).andExpect(content().json("""
                    [{"sessionId":"00000000-0000-4000-8000-000000000021",
                      "hospitalId":"%s","doctorId":"%s","date":"%s",
                      "startTime":"09:00:00","endTime":"12:00:00","timeZone":"Asia/Colombo",
                      "totalCapacity":20,"onlineCapacity":15,"walkInCapacity":5,
                      "onlineRemaining":1,"walkInRemaining":3,
                      "fee":{"amount":"0.00","currency":"LKR"},
                      "checkInOpensAt":"%sT03:00:00Z","checkInCutoffAt":"%sT06:00:00Z","state":"OPEN"}]
                    """.formatted(HOSPITAL, DOCTOR, date, date, date), JsonCompareMode.STRICT));
    }

    @Test
    void filtersByHospitalDoctorDateAndState() throws Exception {
        expectEmpty(OTHER, DOCTOR, date);
        expectEmpty(HOSPITAL, OTHER, date);
        expectEmpty(HOSPITAL, DOCTOR, LocalDate.parse(date).plusDays(1).toString());
        for (String state : new String[]{"DRAFT", "CLOSED"}) {
            jdbc.update("UPDATE doctor_sessions SET state = ?", state);
            expectEmpty(HOSPITAL, DOCTOR, date);
        }
        mvc.perform(get(PATH, HOSPITAL, DOCTOR)).andExpect(status().isBadRequest());
        mvc.perform(get(PATH, HOSPITAL, DOCTOR).param("date", "bad")).andExpect(status().isBadRequest());
    }

    private void expectEmpty(String hospital, String doctor, String day) throws Exception {
        mvc.perform(get(PATH, hospital, doctor).param("date", day))
                .andExpect(status().isOk()).andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "total_capacity = 0, online_capacity = 0, walk_in_capacity = 0",
        "online_capacity = -1", "walk_in_capacity = -1", "online_capacity = 16",
        "online_consumed = 16", "walk_in_consumed = 6", "walk_in_consumed = -1",
        "online_consumed = 14, online_capacity = 13", "fee_amount = -1", "next_number = 0",
        "end_time = start_time", "check_in_cutoff_at = check_in_opens_at",
        "check_in_cutoff_at = check_in_cutoff_at + interval '1 hour'",
        "time_zone = 'Asia/Kolkata'", "doctor_id = '00000000-0000-4000-8000-000000000005'"
    })
    void rejectsInvalidChanges(String change) {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE doctor_sessions SET " + change));
    }

    @Test
    void allowsAdjacentButRejectsOverlappingSessionsAcrossZones() {
        jdbc.update("UPDATE hospitals SET time_zone = 'UTC' WHERE id = ?", UUID.fromString(OTHER));
        jdbc.update("""
                INSERT INTO doctor_assignments (hospital_id, department_id, doctor_id)
                SELECT hospital_id, id, ? FROM departments WHERE hospital_id = ?
                """, UUID.fromString(DOCTOR), UUID.fromString(OTHER));
        // Lakeview runs 03:30–06:30 UTC. Riverside begins exactly when it ends.
        jdbc.update("""
                INSERT INTO doctor_sessions (id, hospital_id, department_id, doctor_id, session_date,
                    start_time, end_time, time_zone, total_capacity, online_capacity, walk_in_capacity,
                    fee_amount, currency, check_in_opens_at, check_in_cutoff_at)
                SELECT gen_random_uuid(), ?, '00000000-0000-4000-8000-000000000013', doctor_id,
                    session_date, '06:30', '08:00', 'UTC', 20, 10, 5, 100, 'LKR',
                    check_in_opens_at, check_in_cutoff_at + interval '1 hour'
                FROM doctor_sessions
                """, UUID.fromString(OTHER));
        var failure = assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE doctor_sessions SET start_time = '06:29' WHERE hospital_id = ?",
                UUID.fromString(OTHER)));
        assertTrue(failure.getMessage().contains("doctor_sessions_no_overlap"));
    }
}
