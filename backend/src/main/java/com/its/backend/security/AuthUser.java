package com.its.backend.security;

import com.its.backend.enums.Role;

import java.util.UUID;

/** The logged-in user as seen by controllers/services (injected with @AuthenticationPrincipal). */
public record AuthUser(UUID id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isPartner() {
        return role == Role.PARTNER;
    }

    public boolean isClient() {
        return role == Role.CLIENT;
    }
}
