package com.convenehub.api.service;

import com.convenehub.api.dto.AuthDtos.*;
import com.convenehub.api.entity.Role;
import com.convenehub.api.entity.User;
import com.convenehub.api.exception.ApiException;
import com.convenehub.api.repository.UserRepository;
import com.convenehub.api.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String fullName = req.fullName() != null ? req.fullName().trim() : "";
        if (fullName.length() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Full name must be at least 2 characters");
        }

        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already in use");
        }

        Role role = Role.fromInput(req.role());
        String tenantId = resolveTenantId(role, req.tenantId());

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(role);
        user.setTenantId(tenantId);
        user.setCampusId(req.campusId());
        user.setPhone(req.phone());
        user.setCity(req.city());

        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshRequest req) {
        try {
            Claims claims = jwtService.parseClaims(req.refreshToken());
            String tokenType = claims.get("tokenType", String.class);
            if (!"refresh".equals(tokenType)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
            }

            UUID userId = jwtService.extractUserId(claims);
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

            return buildAuthResponse(user);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token");
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse me(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return buildAuthResponse(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        return new AuthResponse(
                true,
                UserResponse.from(user),
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user)
        );
    }

    private String resolveTenantId(Role role, String tenantId) {
        if (tenantId != null && !tenantId.isBlank()) {
            return tenantId.trim();
        }
        if (role == Role.admin || role == Role.organizer) {
            return "default-tenant";
        }
        return null;
    }
}
