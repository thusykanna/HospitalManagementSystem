package com.qless.backend;

import com.qless.backend.auth.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
class LocalStaffSeedTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired LoginService login;
    @Autowired RegistrationService registration;

    @Test
    void repeatedSeedCreatesTwoStaffOnlyLogins() {
        var seed = new LocalStaffSeed(jdbc, encoder, "Test-admin-only-123", "Test-doctor-only-123");
        seed.run(null);
        seed.run(null);
        var admin = login.login(new LoginRequest("admin@example.test", "Test-admin-only-123")).user();
        var doctor = login.login(new LoginRequest("doctor@example.test", "Test-doctor-only-123")).user();
        assertTrue(admin.roles().isEmpty());
        assertTrue(doctor.roles().isEmpty());
        UUID hospital = UUID.fromString("00000000-0000-4000-8000-000000000001");
        assertEquals(List.of(new UserResponse.HospitalMembership(hospital,
                List.of("HOSPITAL_ADMIN"), null)), admin.hospitalMemberships());
        assertEquals(List.of(new UserResponse.HospitalMembership(hospital,
                List.of("DOCTOR"), UUID.fromString("00000000-0000-4000-8000-000000000002"))),
                doctor.hospitalMemberships());
    }

    @Test
    void existingPatientCannotGainAdminPrivileges() {
        registration.register(new RegisterRequest("admin@example.test", "Existing-patient-123", "Patient"));
        new LocalStaffSeed(jdbc, encoder, "Test-admin-only-123", "Test-doctor-only-123").run(null);
        var patient = login.login(new LoginRequest("admin@example.test", "Existing-patient-123")).user();
        assertTrue(patient.hospitalMemberships().isEmpty());
    }
}
