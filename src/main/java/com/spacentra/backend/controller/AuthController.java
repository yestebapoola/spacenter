package com.spacentra.backend.controller;

import com.spacentra.backend.dto.AuthResponse;
import com.spacentra.backend.dto.LoginRequest;
import com.spacentra.backend.dto.SignupRequest;
import com.spacentra.backend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AuthController — Handles all authentication-related HTTP endpoints.
 *
 * @RestController = @Controller + @ResponseBody
 *   Every method return value is automatically serialized to JSON.
 *
 * @RequestMapping("/auth") sets the base URL for all methods in this class.
 *   Combined paths: /auth/signup, /auth/login, /auth/create-floor-manager
 *
 * @RequiredArgsConstructor injects AuthService via constructor.
 *
 * Security: All /auth/** endpoints are PERMITTED WITHOUT AUTHENTICATION
 * (configured in SecurityConfig), so the JWT filter is bypassed for these.
 *
 * ┌─────────────────────────────────────────────────────┐
 * │ Endpoint                   │ Auth Required │ Role   │
 * ├────────────────────────────┼───────────────┼────────┤
 * │ POST /auth/signup          │ No            │ None   │
 * │ POST /auth/login           │ No            │ None   │
 * │ POST /auth/create-floor-manager │ Yes      │ OWNER  │
 * └─────────────────────────────────────────────────────┘
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * POST /auth/signup — Register a new OWNER or STARTUP user.
     *
     * @Valid triggers Bean Validation on the request body.
     *   If validation fails (e.g., blank email, short password),
     *   Spring throws MethodArgumentNotValidException BEFORE the method body runs.
     *   GlobalExceptionHandler catches it and returns a 400 with field errors.
     *
     * @param request Deserialized + validated JSON body
     * @return 200 OK with AuthResponse (token + user info)
     *
     * Postman test:
     *   POST http://localhost:8080/auth/signup
     *   Body (raw JSON):
     *   {
     *     "name":     "Alice Owner",
     *     "email":    "alice@example.com",
     *     "password": "password123",
     *     "role":     "OWNER",
     *     "phone":    "9000000001"
     *   }
     */
    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.ok(authService.signup(request));
    }

    /**
     * POST /auth/login — Authenticate an existing user and receive a JWT.
     *
     * @param request Deserialized + validated JSON body with email and password
     * @return 200 OK with AuthResponse (token + user info)
     *         401 Unauthorized if credentials are wrong
     *
     * Postman test:
     *   POST http://localhost:8080/auth/login
     *   Body (raw JSON):
     *   {
     *     "email":    "alice@example.com",
     *     "password": "password123"
     *   }
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * POST /auth/create-floor-manager — Owner creates a Floor Manager account.
     *
     * @PreAuthorize("hasRole('OWNER')") is a method-level security annotation.
     * Before the method body runs, Spring Security checks if the authenticated user
     * has the ROLE_OWNER authority. If not, it throws AccessDeniedException → 403.
     *
     * Authentication authentication — Spring injects the current user's auth object.
     * authentication.getName() returns the email from the JWT subject claim.
     *
     * @param request       Payload with name, email, password, phone for the new manager
     * @param authentication The current OWNER's authentication context
     * @return 200 OK with AuthResponse (no token — manager must login separately)
     *
     * Postman test:
     *   POST http://localhost:8080/auth/create-floor-manager
     *   Headers: Authorization: Bearer <owner-jwt-token>
     *   Body (raw JSON):
     *   {
     *     "name":     "Charlie Manager",
     *     "email":    "charlie@example.com",
     *     "password": "managerpass123",
     *     "role":     "FLOOR_MANAGER",
     *     "phone":    "9000000003"
     *   }
     */
    @PostMapping("/create-floor-manager")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<AuthResponse> createFloorManager(
            @Valid @RequestBody SignupRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(authService.createFloorManager(request, authentication.getName()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<java.util.Map<String, String>> forgotPassword(@RequestBody java.util.Map<String, String> request) {
        authService.forgotPassword(request.get("email"));
        return ResponseEntity.ok(java.util.Map.of("message", "If an account with that email exists, a password reset link has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<java.util.Map<String, String>> resetPassword(@RequestBody java.util.Map<String, String> request) {
        authService.resetPassword(request.get("token"), request.get("password"));
        return ResponseEntity.ok(java.util.Map.of("message", "Password reset successfully."));
    }
}
