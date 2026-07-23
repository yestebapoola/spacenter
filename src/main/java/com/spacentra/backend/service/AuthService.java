package com.spacentra.backend.service;

import com.spacentra.backend.dto.AuthResponse;
import com.spacentra.backend.dto.LoginRequest;
import com.spacentra.backend.dto.SignupRequest;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.enums.Role;
import com.spacentra.backend.exception.CustomException;
import com.spacentra.backend.repository.UserRepository;
import com.spacentra.backend.security.CustomUserDetailsService;
import com.spacentra.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * AuthService — Business logic for all authentication operations.
 *
 * @Service marks this as a Spring service bean (singleton by default).
 * @RequiredArgsConstructor (Lombok) generates a constructor injecting all final fields.
 * @Slf4j (Lombok) provides a logger: log.info(...), log.warn(...), etc.
 *
 * Dependencies injected:
 *   UserRepository         → MongoDB CRUD operations
 *   PasswordEncoder        → BCrypt hashing (from SecurityConfig)
 *   JwtService             → JWT generation
 *   AuthenticationManager  → Spring Security's login verifier
 *   CustomUserDetailsService→ Load UserDetails from MongoDB for JWT generation
 */
import com.spacentra.backend.entity.PasswordResetToken;
import com.spacentra.backend.repository.PasswordResetTokenRepository;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final EmailService emailService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    // ═══════════════════════════════════════════════════════════════════
    // SIGNUP
    // ═══════════════════════════════════════════════════════════════════

    /**
     * signup — Registers a new OWNER or STARTUP user.
     *
     * Flow:
     *   1. Check for duplicate email (throws 409 CONFLICT if found)
     *   2. Reject FLOOR_MANAGER self-registration (throws 403 FORBIDDEN)
     *   3. Hash the raw password using BCrypt
     *   4. Build and save the User document to MongoDB
     *   5. Generate a JWT token for the newly created user
     *   6. Return AuthResponse with token + user info
     *
     * @param request Validated signup payload from the request body
     * @return AuthResponse containing the JWT token and user details
     * @throws CustomException on duplicate email or invalid role
     */
    public AuthResponse signup(SignupRequest request) {
        log.info("Signup attempt for email: {}", request.getEmail());

        // ── Guard 1: Role must be provided for self-registration ────────
        if (request.getRole() == null) {
            throw new CustomException(
                    "Role is required for signup. Use: OWNER or STARTUP",
                    HttpStatus.BAD_REQUEST
            );
        }

        // ── Guard 2: Duplicate email check ──────────────────────────────
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new CustomException(
                    "Email '" + request.getEmail() + "' is already registered",
                    HttpStatus.CONFLICT
            );
        }

        // ── Guard 2: Floor Manager cannot self-register ─────────────────
        // Only an authenticated OWNER can create Floor Manager accounts
        // via the POST /auth/create-floor-manager endpoint.
        if (request.getRole() == Role.FLOOR_MANAGER) {
            throw new CustomException(
                    "Floor Manager accounts cannot be self-registered. An Owner must create them.",
                    HttpStatus.FORBIDDEN
            );
        }

        // ── Step 3: Hash the raw password ───────────────────────────────
        // BCrypt produces a unique 60-character hash (e.g., $2a$10$...).
        // The hash is irreversible — we can only verify, never decrypt.
        String hashedPassword = passwordEncoder.encode(request.getPassword());

        // ── Step 4: Build and persist the User document ─────────────────
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .passwordHash(hashedPassword)
                .role(request.getRole())
                .phone(request.getPhone())
                .createdAt(LocalDateTime.now())
                .build();

        userRepository.save(user);
        log.info("User registered successfully: {} with role: {}", user.getEmail(), user.getRole());

        // Send Welcome Email
        String subject = "Welcome to Spacentra!";
        String htmlContent = "<h2>Welcome, " + user.getName() + "!</h2>" +
                "<p>Your " + user.getRole() + " account has been successfully created.</p>" +
                "<p>We're excited to have you on Spacentra.</p>";
        emailService.sendHtmlEmail(user.getEmail(), subject, htmlContent);

        // ── Step 5: Generate JWT ─────────────────────────────────────────
        // Load the saved user as UserDetails (needed for JWT generation)
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        // Embed role as a custom claim inside the JWT payload
        Map<String, Object> extraClaims = Map.of("role", user.getRole().name());
        String token = jwtService.generateToken(extraClaims, userDetails);

        // ── Step 6: Build and return the response ────────────────────────
        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .id(user.getId())
                .role(user.getRole())
                .name(user.getName())
                .email(user.getEmail())
                .message("User registered successfully")
                .build();
    }

    // ═══════════════════════════════════════════════════════════════════
    // LOGIN
    // ═══════════════════════════════════════════════════════════════════

    /**
     * login — Authenticates an existing user and returns a JWT.
     *
     * Flow:
     *   1. Call AuthenticationManager.authenticate() — this internally:
     *      a. Calls CustomUserDetailsService.loadUserByUsername(email) → loads user from MongoDB
     *      b. Calls passwordEncoder.matches(rawPassword, hashedPassword) → verifies BCrypt hash
     *      c. Throws BadCredentialsException if email not found or password wrong
     *   2. Fetch the full User entity from MongoDB (for role + name info)
     *   3. Generate a JWT token
     *   4. Return AuthResponse with token + user info
     *
     * @param request Validated login payload
     * @return AuthResponse with JWT token
     * @throws org.springframework.security.authentication.BadCredentialsException on wrong credentials
     */
    public AuthResponse login(LoginRequest request) {
        log.info("Login attempt for email/username: {}", request.getEmail());

        // Find the user first to get the actual email if they logged in with employeeId
        User user;
        String identifier = request.getEmail();
        if (identifier != null && identifier.startsWith("FM-")) {
            user = userRepository.findByEmployeeId(identifier)
                    .orElseThrow(() -> new CustomException("Floor Manager not found with Employee ID: " + identifier, HttpStatus.NOT_FOUND));
        } else {
            user = userRepository.findByEmail(identifier)
                    .orElseThrow(() -> new CustomException("User not found with email: " + identifier, HttpStatus.NOT_FOUND));
        }

        // ── Step 1: Delegate authentication to Spring Security ───────────
        // Use the resolved email for authentication
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), request.getPassword())
        );

        if (user.getStatus() != null && user.getStatus() == com.spacentra.backend.enums.UserStatus.SUSPENDED) {
            throw new CustomException("Account is suspended. Please contact support.", HttpStatus.FORBIDDEN);
        }

        // ── Step 3: Generate JWT ─────────────────────────────────────────
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        Map<String, Object> extraClaims = Map.of("role", user.getRole().name());
        String token = jwtService.generateToken(extraClaims, userDetails);

        log.info("Login successful for: {}", user.getEmail());

        // ── Step 4: Return response ───────────────────────────────────────
        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .id(user.getId())
                .role(user.getRole())
                .name(user.getName())
                .email(user.getEmail())
                .message("Login successful")
                .build();
    }

    // ═══════════════════════════════════════════════════════════════════
    // CREATE FLOOR MANAGER (Owner only)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * createFloorManager — Allows an authenticated OWNER to create a FLOOR_MANAGER account.
     *
     * This method is only reachable via POST /auth/create-floor-manager,
     * which is protected by @PreAuthorize("hasRole('OWNER')") in the controller.
     *
     * Note: The returned AuthResponse does NOT include a token.
     * The floor manager must call /auth/login separately to get their token.
     *
     * @param request    Signup payload (name, email, password, phone)
     * @param ownerEmail Email of the OWNER creating this account (from JWT)
     */
    public AuthResponse createFloorManager(SignupRequest request, String ownerEmail) {
        log.info("Owner {} is creating a Floor Manager account for: {}", ownerEmail, request.getEmail());

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new CustomException(
                    "Email '" + request.getEmail() + "' is already registered",
                    HttpStatus.CONFLICT
            );
        }

        User manager = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.FLOOR_MANAGER)     // Force role to FLOOR_MANAGER regardless of request
                .phone(request.getPhone())
                .createdAt(LocalDateTime.now())
                .build();

        userRepository.save(manager);
        log.info("Floor Manager account created: {}", manager.getEmail());

        return AuthResponse.builder()
                .id(manager.getId())
                .role(Role.FLOOR_MANAGER)
                .name(manager.getName())
                .email(manager.getEmail())
                .message("Floor Manager account created successfully by Owner: " + ownerEmail
                        + ". They can now login at POST /auth/login")
                .build();
    }

    // ═══════════════════════════════════════════════════════════════════
    // FORGOT / RESET PASSWORD
    // ═══════════════════════════════════════════════════════════════════
    
    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new CustomException("User not found", HttpStatus.NOT_FOUND));

        // Delete any existing token
        passwordResetTokenRepository.deleteByEmail(email);

        // Generate token
        String token = UUID.randomUUID().toString();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .email(email)
                .token(token)
                .expiryDate(LocalDateTime.now().plusHours(1))
                .build();
        passwordResetTokenRepository.save(resetToken);

        // Email link (using frontend link)
        String resetLink = "http://localhost:5173/reset-password?token=" + token;
        String htmlBody = "<h2>Password Reset Request</h2>" +
                "<p>Hello " + user.getName() + ",</p>" +
                "<p>You have requested to reset your password. Click the link below to set a new password:</p>" +
                "<p><a href=\"" + resetLink + "\" style=\"display:inline-block;padding:10px 20px;background-color:#4CAF50;color:white;text-decoration:none;border-radius:5px;\">Reset Password</a></p>" +
                "<p>If you did not request this, please ignore this email.</p>";
                
        emailService.sendHtmlEmail(user.getEmail(), "Spacentra Password Reset", htmlBody);
        log.info("Password reset token generated and sent for {}", email);
    }
    
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(token)
                .orElseThrow(() -> new CustomException("Invalid or expired token", HttpStatus.BAD_REQUEST));
                
        if (resetToken.getExpiryDate().isBefore(LocalDateTime.now())) {
            passwordResetTokenRepository.deleteById(resetToken.getId());
            throw new CustomException("Token has expired", HttpStatus.BAD_REQUEST);
        }
        
        User user = userRepository.findByEmail(resetToken.getEmail())
                .orElseThrow(() -> new CustomException("User not found", HttpStatus.NOT_FOUND));
                
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        
        passwordResetTokenRepository.deleteById(resetToken.getId());
        log.info("Password reset successful for {}", user.getEmail());
    }
}
