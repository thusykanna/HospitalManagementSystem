package com.qless.backend.auth;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HospitalAccessService {
    private final CurrentUserService currentUsers;

    public HospitalAccessService(CurrentUserService currentUsers) {
        this.currentUsers = currentUsers;
    }

    // Pass the verified JWT from @AuthenticationPrincipal and a server-selected role.
    public UserResponse.HospitalMembership requireRole(
            Jwt principal, UUID hospitalId, Role requiredRole) {
        if (principal == null || principal.getSubject() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

        var user = currentUsers.getCurrentUser(principal.getSubject());
        var membership = user.hospitalMemberships().stream()
                .filter(item -> item.hospitalId().equals(hospitalId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "The requested resource was not found."));

        if (!membership.roles().contains(requiredRole.name())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Access is denied.");
        }
        return membership;
    }
}
