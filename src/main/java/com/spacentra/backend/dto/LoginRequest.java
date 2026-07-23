package com.spacentra.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * LoginRequest — Data Transfer Object for POST /auth/login
 *
 * Contains the minimal credentials needed to authenticate a user.
 * Spring Security's AuthenticationManager uses these to verify identity.
 *
 * Client sends this JSON body:
 * {
 *   "email":    "alice@example.com",
 *   "password": "securepass123"
 * }
 */
@Data
public class LoginRequest {

    /** Email address or Employee ID. */
    @NotBlank(message = "Email/Username is required")
    private String email;

    /** Raw password — compared against the BCrypt hash stored in MongoDB. */
    @NotBlank(message = "Password is required")
    private String password;
}
