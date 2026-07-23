package com.spacentra.backend.enums;

/**
 * Role — Enumeration of all user roles in the Spacentra system.
 *
 * Used in:
 *   - User entity     : stored in MongoDB as the string name (e.g., "OWNER")
 *   - SignupRequest   : supplied by the client during registration
 *   - SecurityConfig  : mapped to Spring Security authority "ROLE_OWNER" etc.
 *   - JwtService      : embedded as a claim in the JWT payload
 *
 * Business rules:
 *   OWNER        → Can self-register; can create FLOOR_MANAGER accounts; full access
 *   STARTUP      → Can self-register; limited to startup-specific endpoints
 *   FLOOR_MANAGER→ Cannot self-register; must be created by an OWNER via the
 *                  POST /auth/create-floor-manager endpoint
 */
public enum Role {

    /** Building / co-working space owner */
    OWNER,

    /** Startup company using the space */
    STARTUP,

    /** Floor manager created by an OWNER */
    FLOOR_MANAGER,
    
    /** Platform Administrator */
    ADMIN
}
