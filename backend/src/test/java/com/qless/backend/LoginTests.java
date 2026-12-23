package com.qless.backend;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.qless.backend.auth.HospitalAccessService;
import com.qless.backend.auth.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import com.qless.backend.auth.RegisterRequest;
import com.qless.backend.auth.RegistrationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BackendApplicationTests.DatabaseConfig.class)
class LoginTests {

    private static final String PASSWORD = "ExampleOnly-Patient-2026!";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    RegistrationService registrationService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    HospitalAccessService access;

    @Autowired
    JwtDecoder decoder;

    private String email;
    private UUID userId;

    @BeforeEach
    void createPatient() {
        email = UUID.randomUUID() + "@example.com";

        userId = registrationService.register(
                new RegisterRequest(email, PASSWORD, "Login Test Patient")
        ).userId();
    }

    @Test
    void successfulLoginAllowsAccessToMe() throws Exception {
        String response = login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.userId")
                        .value(userId.toString()))
                .andExpect(jsonPath("$.user.roles[0]").value("PATIENT"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = JsonPath.read(response, "$.accessToken");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.roles[0]").value("PATIENT"))
                .andExpect(jsonPath("$.hospitalMemberships").isEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        login(email, "Incorrect-Password-2026!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail")
                        .value("Invalid email or password."))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void unknownAccountReturns401() throws Exception {
        login(UUID.randomUUID() + "@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail")
                        .value("Invalid email or password."))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void meWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"));
    }

    @Test
    void disabledAccountCannotLogin() throws Exception {
        jdbcTemplate.update("UPDATE users SET enabled = FALSE WHERE id = ?", userId);

        login(email, PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void disablingAccountBlocksMeWithPreviouslyIssuedToken() throws Exception {
        String response = login(email, PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(response, "$.accessToken");

        jdbcTemplate.update("UPDATE users SET enabled = FALSE WHERE id = ?", userId);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminReceivesHospitalMembership() throws Exception {
        UUID hospitalId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO hospital_memberships (user_id, hospital_id, role)
                VALUES (?, ?, 'HOSPITAL_ADMIN')
                """, userId, hospitalId);

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.hospitalMemberships.length()").value(1))
                .andExpect(jsonPath("$.user.hospitalMemberships[0].hospitalId")
                        .value(hospitalId.toString()))
                .andExpect(jsonPath("$.user.hospitalMemberships[0].roles[0]")
                        .value("HOSPITAL_ADMIN"));
    }

    @Test
    void doctorReceivesHospitalMembership() throws Exception {
        UUID hospitalId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO hospital_memberships (user_id, hospital_id, role, doctor_id)
                VALUES (?, ?, 'DOCTOR', ?)
                """, userId, hospitalId, doctorId);

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.hospitalMemberships.length()").value(1))
                .andExpect(jsonPath("$.user.hospitalMemberships[0].hospitalId")
                        .value(hospitalId.toString()))
                .andExpect(jsonPath("$.user.hospitalMemberships[0].roles[0]")
                        .value("DOCTOR"))
                .andExpect(jsonPath("$.user.hospitalMemberships[0].doctorId")
                        .value(doctorId.toString()));
    }

    @Test
    void disabledMembershipIsExcluded() throws Exception {
        jdbcTemplate.update("""
                INSERT INTO hospital_memberships (user_id, hospital_id, role, enabled)
                VALUES (?, ?, 'RECEPTIONIST', FALSE)
                """, userId, UUID.randomUUID());

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles[0]").value("PATIENT"))
                .andExpect(jsonPath("$.user.hospitalMemberships").isArray())
                .andExpect(jsonPath("$.user.hospitalMemberships").isEmpty());
    }

    @Test
    void adminRoleDoesNotCarryOverToDoctorHospital() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID doctor = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO hospital_memberships (user_id, hospital_id, role, doctor_id)
                VALUES (?, ?, 'HOSPITAL_ADMIN', NULL), (?, ?, 'DOCTOR', ?)
                """, userId, first, userId, second, doctor);
        Jwt jwt = loginPrincipal();

        assertEquals(first, access.requireRole(jwt, first, Role.HOSPITAL_ADMIN).hospitalId());
        assertEquals(doctor, access.requireRole(jwt, second, Role.DOCTOR).doctorId());
        var denied = assertThrows(ResponseStatusException.class,
                () -> access.requireRole(jwt, second, Role.HOSPITAL_ADMIN));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
    }

    @Test
    void unrelatedAndDisabledHospitalMembershipsAreHidden() throws Exception {
        UUID hospital = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO hospital_memberships (user_id, hospital_id, role)
                VALUES (?, ?, 'HOSPITAL_ADMIN')
                """, userId, hospital);
        Jwt jwt = loginPrincipal();
        var unrelated = assertThrows(ResponseStatusException.class,
                () -> access.requireRole(jwt, UUID.randomUUID(), Role.HOSPITAL_ADMIN));
        assertEquals(HttpStatus.NOT_FOUND, unrelated.getStatusCode());

        jdbcTemplate.update("""
                UPDATE hospital_memberships SET enabled = FALSE
                WHERE user_id = ? AND hospital_id = ?
                """, userId, hospital);
        var revoked = assertThrows(ResponseStatusException.class,
                () -> access.requireRole(jwt, hospital, Role.HOSPITAL_ADMIN));
        assertEquals(HttpStatus.NOT_FOUND, revoked.getStatusCode());
    }

    @Test
    void hospitalAccessRequiresAuthentication() {
        var missing = assertThrows(ResponseStatusException.class,
                () -> access.requireRole(null, UUID.randomUUID(), Role.HOSPITAL_ADMIN));
        assertEquals(HttpStatus.UNAUTHORIZED, missing.getStatusCode());
    }

    private Jwt loginPrincipal() throws Exception {
        String response = login(email, PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(response, "$.accessToken");
        return decoder.decode(token);
    }

    private ResultActions login(String email, String password)
            throws Exception {

        // These arguments are controlled test values.
        String json = """
                {
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);

        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
