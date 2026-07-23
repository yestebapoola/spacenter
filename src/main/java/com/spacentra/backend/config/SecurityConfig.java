package com.spacentra.backend.config;

import com.spacentra.backend.security.CustomUserDetailsService;
import com.spacentra.backend.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
/**
 * SecurityConfig — Defines the entire Spring Security configuration.
 *
 * @Configuration  marks this as a Spring configuration class (produces @Bean definitions)
 * @EnableWebSecurity enables Spring Security's web support
 * @EnableMethodSecurity enables @PreAuthorize annotations on controller methods
 *   (needed for fine-grained method-level security checks)
 *
 * In Spring Security 6 (Spring Boot 3.x), the old WebSecurityConfigurerAdapter
 * is REMOVED. Configuration is done purely through @Bean methods.
 *
 * Key Beans defined here:
 *   securityFilterChain   → The main security rulebook
 *   authenticationProvider→ Wires UserDetailsService + PasswordEncoder for login
 *   authenticationManager → Exposed so AuthService can call it during login
 *   passwordEncoder       → BCrypt bean used everywhere for hashing
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** Our JWT filter — runs before Spring Security's default auth filter. */
    private final JwtAuthenticationFilter jwtAuthFilter;

    /** Our MongoDB-backed user details service. */
    private final CustomUserDetailsService userDetailsService;

    /**
     * securityFilterChain — The heart of the security configuration.
     *
     * HttpSecurity is a builder that configures security rules.
     * Each .xxx(...) call configures one aspect of security.
     *
     * Rules are evaluated in order — first matching rule wins.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            // ── CSRF: Disable ───────────────────────────────────────────────
            // CSRF (Cross-Site Request Forgery) protection is for browser-based
            // session authentication. We use stateless JWTs, so CSRF is not needed.
            .csrf(AbstractHttpConfigurer::disable)

            // ── Authorization Rules ─────────────────────────────────────────
            .authorizeHttpRequests(auth -> auth

                // PUBLIC: Signup and Login do not require any token
                .requestMatchers("/auth/**").permitAll()

                // PUBLIC: Payment webhooks and Email responses
                .requestMatchers("/api/payments/webhook", "/api/inquiries/*/email-respond").permitAll()

                // PUBLIC: Viewing space listings is open to everyone
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/spaces", "/api/spaces/**").permitAll()

                // OWNER only: Only users with ROLE_OWNER can access /api/owner/**
                .requestMatchers("/api/owner/**").hasRole("OWNER")

                // STARTUP only: Only users with ROLE_STARTUP can access /api/startup/**
                .requestMatchers("/api/startup/**").hasRole("STARTUP")

                // FLOOR_MANAGER only: Only users with ROLE_FLOOR_MANAGER
                .requestMatchers("/api/manager/**").hasRole("FLOOR_MANAGER")

                // COMMON: Any authenticated user (any role) can access /api/common/**
                .requestMatchers("/api/common/**").authenticated()

                // CATCH-ALL: All other endpoints require authentication
                .anyRequest().authenticated()
            )

            // ── Session Management: Stateless ───────────────────────────────
            // STATELESS = Spring Security never creates an HttpSession.
            // Every request must carry its own JWT token.
            // This is essential for REST APIs.
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // ── Exception Handling: Return JSON for 401/403 ─────────────────
            // Without this, Spring Security returns HTML error pages.
            .exceptionHandling(ex -> ex

                // 401 Unauthorized: No token or invalid token provided
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.getWriter().write(
                        "{\"status\":401,\"error\":\"Unauthorized\"," +
                        "\"message\":\"Authentication required. Provide a valid Bearer token.\"}"
                    );
                })

                // 403 Forbidden: Token valid but role doesn't have access
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.getWriter().write(
                        "{\"status\":403,\"error\":\"Forbidden\"," +
                        "\"message\":\"You do not have permission to access this resource.\"}"
                    );
                })
            )

            // ── Authentication Provider ─────────────────────────────────────
            // Registers our DaoAuthenticationProvider (which uses MongoDB + BCrypt)
            .authenticationProvider(authenticationProvider())

            // ── JWT Filter ──────────────────────────────────────────────────
            // Add our JwtAuthenticationFilter BEFORE Spring Security's default
            // UsernamePasswordAuthenticationFilter.
            // This ensures the JWT is processed first on every request.
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * authenticationProvider — Wires our data source and password encoder.
     *
     * DaoAuthenticationProvider is Spring Security's standard implementation that:
     *   1. Uses a UserDetailsService to load users (our CustomUserDetailsService → MongoDB)
     *   2. Uses a PasswordEncoder to compare passwords (BCrypt)
     *
     * This is what AuthenticationManager uses internally during the login flow.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    /**
     * authenticationManager — Exposes the AuthenticationManager as a Spring bean.
     *
     * By default, the AuthenticationManager is internal to Spring Security.
     * We expose it here so AuthService can inject and call it during /auth/login.
     *
     * AuthenticationConfiguration.getAuthenticationManager() returns the manager
     * pre-configured with our authenticationProvider.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * passwordEncoder — BCrypt password encoder.
     *
     * BCrypt automatically:
     *   - Generates a random salt for each hash
     *   - Applies a cost factor (default: 10 rounds of hashing)
     *   - Produces a 60-character hash string: $2a$10$<salt><hash>
     *
     * Used in:
     *   AuthService.signup()  → encode raw password before saving
     *   DaoAuthenticationProvider → compare provided password with stored hash during login
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:5174", "http://localhost:3000", "http://127.0.0.1:5173"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("Authorization", "Cache-Control", "Content-Type", "Accept"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
