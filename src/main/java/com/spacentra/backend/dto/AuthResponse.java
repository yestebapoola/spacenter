package com.spacentra.backend.dto;

import com.spacentra.backend.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AuthResponse — Response DTO returned by /auth/signup and /auth/login
 *
 * This is the JSON that the client receives upon successful authentication.
 * The client should extract the "token" field and send it in subsequent
 * requests as:  Authorization: Bearer <token>
 *
 * Example response:
 * {
 *   "token":     "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
 *   "tokenType": "Bearer",
 *   "role":      "OWNER",
 *   "name":      "Alice Owner",
 *   "email":     "alice@example.com",
 *   "message":   "Login successful"
 * }
 *
 * @Builder enables:  AuthResponse.builder().token(jwt).role(role).build()
 * @NoArgsConstructor & @AllArgsConstructor are required by @Builder when @Data is present.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    /** The signed JWT token string — to be sent in the Authorization header. */
    private String token;

    /** Always "Bearer" — indicates the token type per RFC 6750. */
    @Builder.Default
    private String tokenType = "Bearer";

    /** The authenticated user's id. */
    private String id;

    /** The authenticated user's role. */
    private Role role;

    /** The authenticated user's display name. */
    private String name;

    /** The authenticated user's email address. */
    private String email;

    /** Human-readable status message (e.g., "Login successful"). */
    private String message;
    
    /** The authenticated user's employeeId, if applicable. */
    private String employeeId;
}
