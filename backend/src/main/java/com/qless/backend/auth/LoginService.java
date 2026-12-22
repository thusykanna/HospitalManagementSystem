package com.qless.backend.auth;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {

    private final AuthenticationManager authenticationManager;
    private final UserAccountRepository repository;
    private final JwtService jwtService;

    public LoginService(
            AuthenticationManager authenticationManager,
            UserAccountRepository repository,
            JwtService jwtService) {

        this.authenticationManager = authenticationManager;
        this.repository = repository;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        Authentication authentication;

        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            request.email(),
                            request.password()
                    )
            );
        } catch (AuthenticationException exception) {
            throw invalidCredentials();
        }

        UserCredentials account = repository
                .findByEmail(authentication.getName())
                .orElseThrow(this::invalidCredentials);

        if (!account.enabled()) {
            throw invalidCredentials();
        }

        List<String> roles = repository.hasPatientAccount(account.userId())
                ? List.of("PATIENT")
                : List.of();

        UserResponse user = new UserResponse(
                account.userId(),
                roles,
                repository.findHospitalMemberships(account.userId())
        );

        AccessToken token = jwtService.issueToken(account.userId());

        return new LoginResponse(
                token.accessToken(),
                token.expiresAt(),
                user
        );
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
        );
    }
}
