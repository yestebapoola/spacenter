package com.spacentra.backend.dto;

import com.spacentra.backend.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * SignupRequest — Data Transfer Object for POST /auth/signup
 *
 * DTOs are simple carrier classes used to move data between the client (HTTP body)
 * and the service layer. They are NOT persisted to the database.
 *
 * @Data (Lombok) generates:
 *   - getters and setters for all fields
 *   - equals() and hashCode()
 *   - toString()
 *
 * Bean Validation Annotations (JSR-380):
 *   Triggered by @Valid on the controller method parameter.
 *   If validation fails, Spring throws MethodArgumentNotValidException,
 *   which GlobalExceptionHandler catches and formats as a JSON error.
 *
 * Client sends this JSON body:
 * {
 *   "name":     "Alice Owner",
 *   "email":    "alice@example.com",
 *   "password": "securepass123",
 *   "role":     "OWNER",
 *   "phone":    "9000000001"
 * }
 */
@Data
public class SignupRequest {

    /** Full name — must not be blank. */
    @NotBlank(message = "Name is required")
    private String name;

    /**
     * Email address — used as the unique login identifier.
     * @Email validates format (must contain @, valid domain etc.)
     */
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    /**
     * Raw password — validated for minimum length here.
     * The raw value is NEVER stored; AuthService hashes it with BCrypt before saving.
     */
    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    /**
     * Requested role — must be OWNER or STARTUP for self-registration.
     * Optional for the /auth/create-floor-manager endpoint (role is forced
     * to FLOOR_MANAGER on the server side regardless of what is sent here).
     * Validated in AuthService, not here, so this field is intentionally nullable.
     */
    private Role role;

    /** Optional contact phone number. */
    private String phone;
}
