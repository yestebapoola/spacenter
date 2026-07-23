package com.spacentra.backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * GlobalExceptionHandler — Centralised error handling for the entire application.
 *
 * @RestControllerAdvice = @ControllerAdvice + @ResponseBody
 *   Intercepts exceptions thrown from ANY @RestController in the app.
 *   Returns a consistent JSON structure instead of Spring Boot's default HTML error page.
 *
 * Without this class, clients would receive HTML "Whitelabel Error Page" for errors.
 * With it, every error returns structured JSON like:
 * {
 *   "timestamp": "2024-01-01T10:00:00",
 *   "status":    409,
 *   "error":     "Conflict",
 *   "message":   "Email already registered"
 * }
 *
 * @ExceptionHandler(XyzException.class)
 *   Registers a method as a handler for a specific exception type.
 *   Spring Security exceptions (AccessDeniedException, BadCredentialsException)
 *   are caught here and returned as proper JSON.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles our own CustomException.
     * The HTTP status is determined by the exception itself (e.g., CONFLICT, FORBIDDEN).
     */
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<Map<String, Object>> handleCustomException(CustomException ex) {
        Map<String, Object> error = buildErrorBody(
                ex.getStatus().value(),
                ex.getStatus().getReasonPhrase(),
                ex.getMessage()
        );
        return ResponseEntity.status(ex.getStatus()).body(error);
    }

    /**
     * Handles Bean Validation failures triggered by @Valid on controller parameters.
     * Returns a map of field name → error message so clients know exactly which field failed.
     *
     * Example response:
     * {
     *   "status": 400,
     *   "error":  "Validation Failed",
     *   "fieldErrors": {
     *     "email":    "Invalid email format",
     *     "password": "Password must be at least 6 characters"
     *   }
     * }
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException ex) {
        ex.printStackTrace();
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", LocalDateTime.now().toString());
        error.put("status", HttpStatus.BAD_REQUEST.value());
        error.put("error", "Validation Failed");
        error.put("fieldErrors", fieldErrors);
        return ResponseEntity.badRequest().body(error);
    }

    /**
     * Handles invalid credentials during login.
     * BadCredentialsException is thrown by Spring Security's AuthenticationManager
     * when the email/password combination is wrong.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, Object>> handleBadCredentials(BadCredentialsException ex) {
        Map<String, Object> error = buildErrorBody(
                HttpStatus.UNAUTHORIZED.value(),
                "Unauthorized",
                "Invalid email or password"
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    /**
     * Handles role-based access violations.
     * AccessDeniedException is thrown by Spring Security when an authenticated user
     * tries to access an endpoint that requires a different role.
     * Example: STARTUP user tries to call /api/owner/dashboard
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
        Map<String, Object> error = buildErrorBody(
                HttpStatus.FORBIDDEN.value(),
                "Forbidden",
                "You do not have permission to access this resource"
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    /**
     * Handles ResponseStatusException to return the correct HTTP status code.
     */
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatusException(org.springframework.web.server.ResponseStatusException ex) {
        ex.printStackTrace();
        Map<String, Object> error = buildErrorBody(
                ex.getStatusCode().value(),
                ex.getStatusCode().toString(),
                ex.getReason() != null ? ex.getReason() : ex.getMessage()
        );
        return ResponseEntity.status(ex.getStatusCode()).body(error);
    }

    /**
     * Catch-all handler for any unhandled exceptions.
     * Prevents stack traces from leaking to clients.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        ex.printStackTrace();
        Map<String, Object> error = buildErrorBody(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected error occurred: " + ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }

    /** Helper: builds the standard error response map. */
    private Map<String, Object> buildErrorBody(int status, String error, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status);
        body.put("error", error);
        body.put("message", message);
        return body;
    }
}
