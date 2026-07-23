package com.spacentra.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * TestController — Role-protected endpoints for Postman verification.
 *
 * These endpoints exist SOLELY to demonstrate and test that:
 *   1. JWT tokens are validated correctly
 *   2. Role-based access control (RBAC) works as expected
 *
 * Each endpoint is protected by a combination of:
 *   a) URL-level rules in SecurityConfig (requestMatchers)
 *   b) Method-level rules via @PreAuthorize annotations
 *
 * Both layers of protection are in place — the redundancy ensures
 * that even if SecurityConfig rules change, method-level protection holds.
 *
 * ┌────────────────────────────────────────┬─────────────────┬──────────────────┐
 * │ Endpoint                               │ Required Role   │ Returns          │
 * ├────────────────────────────────────────┼─────────────────┼──────────────────┤
 * │ GET /api/owner/dashboard               │ OWNER only      │ Welcome message  │
 * │ GET /api/startup/dashboard             │ STARTUP only    │ Welcome message  │
 * │ GET /api/manager/dashboard             │ FLOOR_MANAGER   │ Welcome message  │
 * │ GET /api/common/dashboard              │ Any auth user   │ Welcome message  │
 * └────────────────────────────────────────┴─────────────────┴──────────────────┘
 */
@RestController
public class TestController {

    /**
     * GET /api/owner/dashboard
     * Accessible ONLY by users with ROLE_OWNER.
     * Any other role (STARTUP, FLOOR_MANAGER) receives 403 Forbidden.
     * No token at all receives 401 Unauthorized.
     *
     * Postman test:
     *   GET http://localhost:8080/api/owner/dashboard
     *   Headers: Authorization: Bearer <owner-token>
     *   Expected: 200 OK
     *   With startup token: 403 Forbidden
     *   Without token: 401 Unauthorized
     */
    @GetMapping("/api/owner/dashboard")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<Map<String, String>> ownerDashboard(Authentication authentication) {
        return ResponseEntity.ok(Map.of(
                "message", "🏢 Welcome to the Owner Dashboard!",
                "user", authentication.getName(),
                "role", "OWNER",
                "access", "Full administrative control"
        ));
    }

    /**
     * GET /api/startup/dashboard
     * Accessible ONLY by users with ROLE_STARTUP.
     *
     * Postman test:
     *   GET http://localhost:8080/api/startup/dashboard
     *   Headers: Authorization: Bearer <startup-token>
     *   Expected: 200 OK
     */
    @GetMapping("/api/startup/dashboard")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<Map<String, String>> startupDashboard(Authentication authentication) {
        return ResponseEntity.ok(Map.of(
                "message", "🚀 Welcome to the Startup Dashboard!",
                "user", authentication.getName(),
                "role", "STARTUP",
                "access", "Startup workspace management"
        ));
    }

    /**
     * GET /api/manager/dashboard
     * Accessible ONLY by users with ROLE_FLOOR_MANAGER.
     *
     * Postman test:
     *   GET http://localhost:8080/api/manager/dashboard
     *   Headers: Authorization: Bearer <manager-token>
     *   Expected: 200 OK
     */
    @GetMapping("/api/manager/dashboard")
    @PreAuthorize("hasRole('FLOOR_MANAGER')")
    public ResponseEntity<Map<String, String>> managerDashboard(Authentication authentication) {
        return ResponseEntity.ok(Map.of(
                "message", "🔑 Welcome to the Floor Manager Dashboard!",
                "user", authentication.getName(),
                "role", "FLOOR_MANAGER",
                "access", "Floor management and operations"
        ));
    }

    /**
     * GET /api/common/dashboard
     * Accessible by ANY authenticated user regardless of role.
     * No token → 401 Unauthorized.
     *
     * Postman test:
     *   GET http://localhost:8080/api/common/dashboard
     *   Headers: Authorization: Bearer <any-valid-token>
     *   Expected: 200 OK (with user info from their JWT)
     */
    @GetMapping("/api/common/dashboard")
    public ResponseEntity<Map<String, String>> commonDashboard(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .findFirst()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .orElse("UNKNOWN");

        return ResponseEntity.ok(Map.of(
                "message", "✅ You are authenticated!",
                "user", authentication.getName(),
                "role", role,
                "access", "Common shared area"
        ));
    }
}
