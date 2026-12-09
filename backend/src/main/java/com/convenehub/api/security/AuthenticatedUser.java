package com.convenehub.api.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID id,
        String email,
        String role,
        String tenantId
) {
}
