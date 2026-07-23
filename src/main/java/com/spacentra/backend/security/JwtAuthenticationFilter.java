package com.spacentra.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JwtAuthenticationFilter — Intercepts every HTTP request and validates JWT tokens.
 *
 * Extends OncePerRequestFilter:
 *   Guarantees this filter runs exactly once per request, even in redirect chains.
 *   Spring Boot automatically registers all @Component filters.
 *
 * Position in the filter chain (configured in SecurityConfig):
 *   ... → JwtAuthenticationFilter → UsernamePasswordAuthenticationFilter → ...
 *
 * Request processing flow:
 * ┌─────────────────────────────────────────────────────────────────────────┐
 * │ 1. Extract Authorization header from request                            │
 * │ 2. If missing or not "Bearer ...", skip to next filter (→ 401 later)   │
 * │ 3. Extract JWT string from header (after "Bearer ")                    │
 * │ 4. Extract email (subject) from JWT                                     │
 * │ 5. If valid email and security context is empty:                        │
 * │    a. Load UserDetails from MongoDB                                      │
 * │    b. Validate token against UserDetails                                 │
 * │    c. Create authentication token and set in SecurityContext            │
 * │ 6. Continue filter chain                                                │
 * └─────────────────────────────────────────────────────────────────────────┘
 *
 * SecurityContextHolder:
 *   A thread-local store that holds the current user's authentication.
 *   After setting it here, every downstream component (controllers, @PreAuthorize)
 *   can call SecurityContextHolder.getContext().getAuthentication() to get the user.
 *
 * @Slf4j (Lombok) generates: private static final Logger log = LoggerFactory.getLogger(...)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Service to parse and validate JWT tokens. */
    private final JwtService jwtService;

    /** Service to load UserDetails from MongoDB by email. */
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // ── Step 1: Extract the Authorization header ──────────────────────
        final String authHeader = request.getHeader("Authorization");

        // ── Step 2: If no Bearer token, pass through (public endpoints) ───
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        // ── Step 3: Extract JWT string (everything after "Bearer ") ───────
        final String jwt = authHeader.substring(7);
        final String userEmail;

        // ── Step 4: Extract email from JWT; if malformed/expired, skip ────
        try {
            userEmail = jwtService.extractEmail(jwt);
        } catch (io.jsonwebtoken.security.SignatureException e) {
            log.warn("JWT parsing failed for request to {}: {}", request.getRequestURI(), e.getMessage());
            log.warn("Failed token was: {}", jwt);
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("{\"error\": \"Unauthorized\", \"message\": \"Invalid JWT signature\"}");
            return;
        } catch (Exception e) {
            // Token is invalid (expired, malformed, wrong signature, etc.)
            // Log for debugging; continue chain (Spring Security will reject with 401)
            log.warn("JWT parsing failed for request to {}: {}", request.getRequestURI(), e.getMessage());
            filterChain.doFilter(request, response);
            return;
        }

        // ── Step 5: Authenticate if email is found and context is empty ───
        // SecurityContextHolder.getContext().getAuthentication() == null
        //   means this request hasn't been authenticated yet
        if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {

            // Load user from MongoDB
            UserDetails userDetails = userDetailsService.loadUserByUsername(userEmail);

            // ── Step 5b: Validate token against the loaded user ───────────
            if (jwtService.isTokenValid(jwt, userDetails)) {

                // Create a Spring Security authentication token.
                // UsernamePasswordAuthenticationToken(principal, credentials, authorities)
                //   principal    = UserDetails (contains email, role)
                //   credentials  = null (we use JWT, not passwords here)
                //   authorities  = ["ROLE_OWNER"] / ["ROLE_STARTUP"] / ["ROLE_FLOOR_MANAGER"]
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );

                // Attach request details (IP, session ID) to the auth token
                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                // ── Step 5c: Store authentication in thread-local context ─
                // This is what makes the user "authenticated" for this request.
                // All @PreAuthorize checks and hasRole() rules read from here.
                SecurityContextHolder.getContext().setAuthentication(authToken);

                log.debug("Authenticated user: {} with role: {}", userEmail, userDetails.getAuthorities());
            }
        }

        // ── Step 6: Continue the filter chain ─────────────────────────────
        filterChain.doFilter(request, response);
    }
}
