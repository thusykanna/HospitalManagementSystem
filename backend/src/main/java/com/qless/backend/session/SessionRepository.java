package com.qless.backend.session;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class SessionRepository {
    private final JdbcTemplate jdbc;

    SessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<SessionAvailabilityDto> findOpen(UUID hospitalId, UUID doctorId, LocalDate date) {
        return jdbc.query("""
                SELECT id, start_time, end_time, time_zone, total_capacity,
                       online_capacity, walk_in_capacity,
                       online_capacity - online_consumed AS online_remaining,
                       walk_in_capacity - walk_in_consumed AS walk_in_remaining,
                       fee_amount, currency, check_in_opens_at, check_in_cutoff_at, state
                FROM doctor_sessions
                WHERE hospital_id = ? AND doctor_id = ? AND session_date = ? AND state = 'OPEN'
                ORDER BY start_time, id
                """, (rs, row) -> new SessionAvailabilityDto(
                        rs.getObject("id", UUID.class), hospitalId, doctorId, date,
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class), rs.getString("time_zone"),
                        rs.getInt("total_capacity"), rs.getInt("online_capacity"),
                        rs.getInt("walk_in_capacity"), rs.getInt("online_remaining"),
                        rs.getInt("walk_in_remaining"),
                        new SessionAvailabilityDto.Fee(rs.getBigDecimal("fee_amount").toPlainString(),
                                rs.getString("currency")),
                        rs.getTimestamp("check_in_opens_at").toInstant(),
                        rs.getTimestamp("check_in_cutoff_at").toInstant(), rs.getString("state")),
                hospitalId, doctorId, date);
    }
}
