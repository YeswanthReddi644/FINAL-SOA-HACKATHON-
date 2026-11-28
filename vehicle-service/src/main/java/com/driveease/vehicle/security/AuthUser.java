package com.driveease.vehicle.security;

/** Authenticated principal extracted from a validated JWT. */
public record AuthUser(Long userId, String username, String role) {
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
