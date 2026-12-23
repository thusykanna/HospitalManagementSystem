package com.qless.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BackendApplicationTests.DatabaseConfig.class)
class RegistrationTests {

    private static final String PASSWORD = "ExampleOnly-Patient-2026!";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void registrationCreatesPatientAndHashesPassword() throws Exception {
        register("SUCCESS@example.com", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").isNotEmpty())
                .andExpect(jsonPath("$.email").value("success@example.com"))
                .andExpect(jsonPath("$.displayName").value("Test Patient"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String storedHash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM users WHERE email = ?",
                String.class,
                "success@example.com"
        );

        assertNotEquals(PASSWORD, storedHash);
        assertTrue(passwordEncoder.matches(PASSWORD, storedHash));
        assertFalse(passwordEncoder.matches(
                "AnIncorrectPassword!", storedHash));

        Integer patientCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM patient_accounts p
                JOIN users u ON u.id = p.user_id
                WHERE u.email = ?
                """,
                Integer.class,
                "success@example.com"
        );

        assertEquals(Integer.valueOf(1), patientCount);
    }

    @Test
    void duplicateEmailReturns409WithoutCreatingAnotherUser()
            throws Exception {

        register("duplicate@example.com", PASSWORD)
                .andExpect(status().isCreated());

        register("DUPLICATE@example.com", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        assertEquals(1, userCount("duplicate@example.com"));
    }

    @Test
    void invalidEmailReturns400WithoutSavingUser() throws Exception {
        register("not-an-email", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertEquals(0, userCount("not-an-email"));
    }

    @Test
    void shortPasswordReturns400WithoutSavingUser() throws Exception {
        register("short-password@example.com", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertEquals(0, userCount("short-password@example.com"));
    }

    private ResultActions register(String email, String password)
            throws Exception {

        // These arguments are controlled test values.
        String json = """
                {
                  "email": "%s",
                  "password": "%s",
                  "displayName": "Test Patient"
                }
                """.formatted(email, password);

        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private int userCount(String email) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = ?",
                Integer.class,
                email
        );
    }
}