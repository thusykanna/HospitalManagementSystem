package com.qless.backend.auth;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.Locale;
import java.util.Optional;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class UserAccountRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void createPatient(
            UUID userId,
            String email,
            String passwordHash,
            String displayName,
            Instant createdAt) {

        OffsetDateTime timestamp = createdAt.atOffset(ZoneOffset.UTC);

        jdbcTemplate.update(
                """
                INSERT INTO users (
                    id, email, password_hash, display_name, created_at
                )
                VALUES (?, ?, ?, ?, ?)
                """,
                userId,
                email,
                passwordHash,
                displayName,
                timestamp
        );

        jdbcTemplate.update(
                """
                INSERT INTO patient_accounts (user_id, created_at)
                VALUES (?, ?)
                """,
                userId,
                timestamp
        );
    }
    public Optional<UserCredentials> findByEmail(String email) {
    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

    return jdbcTemplate.query(
            """
            SELECT id, email, password_hash, enabled
            FROM users
            WHERE lower(btrim(email)) = ?
            """,
            (resultSet, rowNumber) -> new UserCredentials(
                    resultSet.getObject("id", UUID.class),
                    resultSet.getString("email"),
                    resultSet.getString("password_hash"),
                    resultSet.getBoolean("enabled")
            ),
            normalizedEmail
    ).stream().findFirst();
}
public boolean hasPatientAccount(UUID userId) {
    Boolean exists = jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1
                FROM patient_accounts
                WHERE user_id = ?
            )
            """,
            Boolean.class,
            userId
    );

    return Boolean.TRUE.equals(exists);
}
public Optional<UserCredentials> findById(UUID userId) {
    return jdbcTemplate.query(
            """
            SELECT id, email, password_hash, enabled
            FROM users
            WHERE id = ?
            """,
            (resultSet, rowNumber) -> new UserCredentials(
                    resultSet.getObject("id", UUID.class),
                    resultSet.getString("email"),
                    resultSet.getString("password_hash"),
                    resultSet.getBoolean("enabled")
            ),
            userId
    ).stream().findFirst();
}
public List<UserResponse.HospitalMembership>
        findHospitalMemberships(UUID userId) {

    return jdbcTemplate.query(
            """
            SELECT hospital_id,
                   array_agg(role::text ORDER BY role) AS roles,
                   (array_agg(doctor_id)
                       FILTER (WHERE doctor_id IS NOT NULL))[1]
                       AS doctor_id
            FROM hospital_memberships
            WHERE user_id = ?
              AND enabled = TRUE
            GROUP BY hospital_id
            ORDER BY hospital_id
            """,
            (rs, rowNum) -> new UserResponse.HospitalMembership(
                    rs.getObject("hospital_id", UUID.class),
                    List.of((String[]) rs.getArray("roles").getArray()),
                    rs.getObject("doctor_id", UUID.class)
            ),
            userId
    );
}
}