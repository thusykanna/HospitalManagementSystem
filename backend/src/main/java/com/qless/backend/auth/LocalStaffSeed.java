package com.qless.backend.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
@ConditionalOnProperty(name = "qless.seed.staff", havingValue = "true")
public class LocalStaffSeed implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final String adminPassword;
    private final String doctorPassword;

    public LocalStaffSeed(JdbcTemplate jdbc, PasswordEncoder encoder,
            @Value("${QLESS_ADMIN_PASSWORD}") String adminPassword,
            @Value("${QLESS_DOCTOR_PASSWORD}") String doctorPassword) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.adminPassword = adminPassword;
        this.doctorPassword = doctorPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminPassword.equals(doctorPassword)) {
            throw new IllegalArgumentException("Use different staff passwords.");
        }
        create("admin@example.test", "Demo Administrator", adminPassword,
                Role.HOSPITAL_ADMIN, null);
        create("doctor@example.test", "Demo Doctor", doctorPassword,
                Role.DOCTOR, UUID.fromString("00000000-0000-4000-8000-000000000002"));
    }

    private void create(String email, String name, String password, Role role, UUID doctorId) {
        if (password.isBlank() || password.codePointCount(0, password.length()) < 15
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Use 15 or more characters and at most 72 UTF-8 bytes.");
        }
        // Only a newly inserted user can receive a membership. Never promote an existing account.
        jdbc.update("""
                WITH created AS (
                    INSERT INTO users (id, email, display_name, password_hash)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT (lower(btrim(email))) DO NOTHING
                    RETURNING id
                )
                INSERT INTO hospital_memberships (user_id, hospital_id, role, doctor_id)
                SELECT id, '00000000-0000-4000-8000-000000000001'::uuid, ?, ? FROM created
                """, UUID.randomUUID(), email, name, encoder.encode(password), role.name(), doctorId);
    }
}
