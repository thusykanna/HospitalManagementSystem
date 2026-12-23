package com.qless.backend;

import java.util.UUID;

import com.qless.backend.auth.RegisterRequest;
import com.qless.backend.auth.RegistrationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(BackendApplicationTests.DatabaseConfig.class)
class AuthenticationTests {

    private static final String PASSWORD = "ExampleOnly-Patient-2026!";

    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    RegistrationService registrationService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private String email;

    @BeforeEach
    void createTestPatient() {
        email = UUID.randomUUID() + "@example.com";

        registrationService.register(
                new RegisterRequest(
                        email,
                        PASSWORD,
                        "Authentication Test Patient"
                )
        );
    }

    @Test
    void correctPasswordAuthenticatesUser() {
        Authentication result = authenticate(email, PASSWORD);

        assertTrue(result.isAuthenticated());
        assertEquals(email, result.getName());
        assertNull(result.getCredentials());
    }

    @Test
    void incorrectPasswordIsRejected() {
        assertThrows(
                BadCredentialsException.class,
                () -> authenticate(email, "Incorrect-Password-2026!")
        );
    }

    @Test
    void unknownAccountIsRejected() {
        String unknownEmail = UUID.randomUUID() + "@example.com";

        assertThrows(
                BadCredentialsException.class,
                () -> authenticate(unknownEmail, PASSWORD)
        );
    }

    @Test
    void disabledAccountIsRejected() {
        jdbcTemplate.update(
                "UPDATE users SET enabled = FALSE WHERE email = ?",
                email
        );

        assertThrows(
                DisabledException.class,
                () -> authenticate(email, PASSWORD)
        );
    }

    private Authentication authenticate(String email, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        email,
                        password
                )
        );
    }
}