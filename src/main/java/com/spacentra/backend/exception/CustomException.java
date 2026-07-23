package com.spacentra.backend.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CustomException — Application-specific runtime exception.
 *
 * Extends RuntimeException so it does not need to be declared in method signatures.
 * Carries an HttpStatus so GlobalExceptionHandler knows which HTTP status code to return.
 *
 * Usage example:
 *   throw new CustomException("Email already registered", HttpStatus.CONFLICT);
 *
 * Flow:
 *   AuthService throws CustomException
 *     → propagates up through AuthController
 *       → caught by GlobalExceptionHandler (@RestControllerAdvice)
 *         → returns JSON error with the appropriate HTTP status code
 *
 * @Getter (Lombok) generates a getStatus() method for the status field.
 * The message is inherited from RuntimeException and accessible via getMessage().
 */
@Getter
public class CustomException extends RuntimeException {

    /** The HTTP status code to return in the error response. */
    private final HttpStatus status;

    /**
     * @param message Human-readable description of what went wrong
     * @param status  HTTP status code (e.g., CONFLICT, NOT_FOUND, FORBIDDEN)
     */
    public CustomException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }
}
