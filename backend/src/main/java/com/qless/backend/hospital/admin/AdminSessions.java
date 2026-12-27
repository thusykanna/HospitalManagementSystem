package com.qless.backend.hospital.admin;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.qless.backend.hospital.admin.AdminModels.*;

@Service
@Transactional
class AdminSessions {
    private final NamedParameterJdbcTemplate jdbc;
    private final AdminCatalog catalog;

    AdminSessions(NamedParameterJdbcTemplate jdbc, AdminCatalog catalog) {
        this.jdbc = jdbc;
        this.catalog = catalog;
    }

    private static final String BY_ID = " WHERE hospital_id = :hospital AND id = :id";
    private static final RowMapper<SessionView> VIEW = (rs, row) -> new SessionView(
            rs.getObject("id", UUID.class), rs.getObject("hospital_id", UUID.class),
            rs.getString("time_zone"), new SessionInput(
                    rs.getObject("department_id", UUID.class), rs.getObject("doctor_id", UUID.class),
                    rs.getObject("session_date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                    rs.getObject("end_time", LocalTime.class), rs.getInt("total_capacity"),
                    rs.getInt("online_capacity"), rs.getInt("walk_in_capacity"),
                    new Fee(rs.getBigDecimal("fee_amount").toPlainString(), rs.getString("currency")),
                    rs.getTimestamp("check_in_opens_at").toInstant(),
                    rs.getTimestamp("check_in_cutoff_at").toInstant(), State.valueOf(rs.getString("state"))),
            rs.getInt("online_consumed"), rs.getInt("walk_in_consumed"), rs.getInt("next_number"));

    List<SessionView> list(UUID hospital) {
        return jdbc.query("""
                SELECT * FROM doctor_sessions WHERE hospital_id = :hospital
                ORDER BY session_date, start_time, id
                """, new MapSqlParameterSource("hospital", hospital), VIEW);
    }

    SessionView get(UUID hospital, UUID id) {
        return find(hospital, id, false);
    }

    private SessionView find(UUID hospital, UUID id, boolean lock) {
        return jdbc.query("SELECT * FROM doctor_sessions" + BY_ID + (lock ? " FOR UPDATE" : ""),
                key(hospital, id), VIEW).stream().findFirst().orElseThrow(AdminModels::missing);
    }

    SessionView create(UUID hospital, SessionInput input) {
        UUID id = UUID.randomUUID();
        requireFound(jdbc.update("""
                INSERT INTO doctor_sessions (id, hospital_id, department_id, doctor_id, time_zone,
                    session_date, start_time, end_time, total_capacity, online_capacity, walk_in_capacity,
                    fee_amount, currency, check_in_opens_at, check_in_cutoff_at, state)
                SELECT :id, id, :department, :doctor, time_zone, :date, :start, :end, :total,
                       :online, :walkIn, :amount, :currency, :opens, :cutoff, :state
                FROM hospitals WHERE id = :hospital
                """, parameters(hospital, id, input)));
        return get(hospital, id);
    }

    SessionView update(UUID hospital, UUID id, SessionInput input) {
        var current = find(hospital, id, true);
        var old = current.configuration();
        if (old.state() == State.CLOSED && input.state() != State.CLOSED) {
            throw new DataIntegrityViolationException("Closed sessions cannot reopen");
        }
        if (current.hasHistory() && (!old.departmentId().equals(input.departmentId())
                || !old.doctorId().equals(input.doctorId()) || !old.date().equals(input.date())
                || !old.startTime().equals(input.startTime()) || !old.endTime().equals(input.endTime())
                || !old.checkInOpensAt().equals(input.checkInOpensAt())
                || !old.checkInCutoffAt().equals(input.checkInCutoffAt())
                || input.state() == State.DRAFT)) {
            throw new DataIntegrityViolationException("Existing admissions require the original schedule");
        }
        // V5 checks each allocation against the stored consumed counts on this same row.
        jdbc.update("""
                UPDATE doctor_sessions SET department_id = :department, doctor_id = :doctor,
                    session_date = :date, start_time = :start, end_time = :end, total_capacity = :total,
                    online_capacity = :online, walk_in_capacity = :walkIn, fee_amount = :amount,
                    currency = :currency, check_in_opens_at = :opens, check_in_cutoff_at = :cutoff,
                    state = :state
                """ + BY_ID, parameters(hospital, id, input));
        return get(hospital, id);
    }

    SessionView close(UUID hospital, UUID id) {
        requireFound(jdbc.update("UPDATE doctor_sessions SET state = 'CLOSED'" + BY_ID, key(hospital, id)));
        return get(hospital, id);
    }

    void delete(UUID hospital, UUID id) {
        if (find(hospital, id, true).hasHistory()) {
            throw new DataIntegrityViolationException("Close sessions with admission history");
        }
        jdbc.update("DELETE FROM doctor_sessions" + BY_ID, key(hospital, id));
    }

    private MapSqlParameterSource key(UUID hospital, UUID id) {
        return new MapSqlParameterSource("hospital", hospital).addValue("id", id);
    }

    private MapSqlParameterSource parameters(UUID hospital, UUID id, SessionInput input) {
        catalog.assignment(hospital, input.departmentId(), input.doctorId());
        return key(hospital, id).addValue("department", input.departmentId())
                .addValue("doctor", input.doctorId()).addValue("date", input.date())
                .addValue("start", input.startTime()).addValue("end", input.endTime())
                .addValue("total", input.totalCapacity()).addValue("online", input.onlineCapacity())
                .addValue("walkIn", input.walkInCapacity()).addValue("amount", new BigDecimal(input.fee().amount()))
                .addValue("currency", input.fee().currency()).addValue("state", input.state().name())
                .addValue("opens", Timestamp.from(input.checkInOpensAt()))
                .addValue("cutoff", Timestamp.from(input.checkInCutoffAt()));
    }
}
