package com.qless.backend.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistrationService {

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public RegistrationService(
            UserAccountRepository repository,
            PasswordEncoder passwordEncoder,
            Clock clock) {

        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public RegisterResponse register(RegisterRequest request) {
        String password = request.password();

        if (password == null || password.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A password is required."
            );
        }

        int characterCount = password.codePointCount(
                0, password.length());

        int byteCount = password.getBytes(
                StandardCharsets.UTF_8).length;

        if (characterCount < 15 || byteCount > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 15 characters "
                            + "and use no more than 72 UTF-8 bytes."
            );
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        String displayName = request.displayName().trim();
        UUID userId = UUID.randomUUID();
        Instant createdAt = Instant.now(clock);

        String passwordHash = passwordEncoder.encode(password);

        try {
            repository.createPatient(
                    userId,
                    email,
                    passwordHash,
                    displayName,
                    createdAt
            );
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with those details already exists."
            );
        }

        return new RegisterResponse(userId, email, displayName);
    }
}