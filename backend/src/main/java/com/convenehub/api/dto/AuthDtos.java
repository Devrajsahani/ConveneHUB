package com.convenehub.api.dto;

import com.convenehub.api.entity.User;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @JsonAlias("full_name") String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "Password must be at least 6 characters") String password,
            String role,
            String tenantId,
            String campusId,
            String phone,
            String city
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record UserResponse(
            UUID id,
            String fullName,
            String full_name,
            String email,
            String phone,
            String city,
            String role,
            String canonical_role,
            String tenantId,
            String campusId,
            Instant created_at
    ) {
        public static UserResponse from(User user) {
            String roleName = user.getRole().name();
            return new UserResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getPhone(),
                    user.getCity(),
                    roleName,
                    roleName,
                    user.getTenantId(),
                    user.getCampusId(),
                    user.getCreatedAt()
            );
        }
    }

    public record AuthResponse(
            boolean success,
            UserResponse user,
            String accessToken,
            String refreshToken
    ) {}
}
