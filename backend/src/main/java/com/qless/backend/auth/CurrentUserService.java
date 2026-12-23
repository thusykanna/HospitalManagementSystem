package com.qless.backend.auth;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CurrentUserService {

    private final UserAccountRepository repository;

    public CurrentUserService(UserAccountRepository repository) {
        this.repository = repository;
    }

    public UserResponse getCurrentUser(String subject) {
        UUID userId;

        try {
            userId = UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw unauthorized();
        }

        UserCredentials account = repository.findById(userId)
                .orElseThrow(this::unauthorized);

        if (!account.enabled()) {
            throw unauthorized();
        }

        List<String> roles = repository.hasPatientAccount(userId)
                ? List.of("PATIENT")
                : List.of();

        return new UserResponse(
                userId,
                roles,
                repository.findHospitalMemberships(userId)
        );
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authentication is required."
        );
    }
}
