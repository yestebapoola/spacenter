package com.spacentra.backend.security;

import com.spacentra.backend.entity.User;
import com.spacentra.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CustomUserDetailsService — Bridge between our MongoDB User and Spring Security.
 *
 * Spring Security needs a UserDetailsService to look up users during authentication.
 * It expects to receive a UserDetails object (interface) containing:
 *   - username  (we use email)
 *   - password  (BCrypt hash)
 *   - authorities (roles/permissions)
 *
 * WITHOUT this class, Spring Security would look for users in an in-memory store
 * (or use its own default). By implementing UserDetailsService and registering it
 * in SecurityConfig, we tell Spring Security to load users from MongoDB.
 *
 * @RequiredArgsConstructor (Lombok) generates:
 *   public CustomUserDetailsService(UserRepository userRepository) { ... }
 * This is constructor-based dependency injection (preferred over @Autowired field injection).
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    /** Injected repository for querying the MongoDB users collection. */
    private final UserRepository userRepository;

    /**
     * loadUserByUsername — Called by Spring Security during authentication.
     *
     * Despite the method name "ByUsername", we use EMAIL as the identifier.
     * (Spring Security's "username" concept maps to our "email".)
     *
     * Called in two places:
     *   1. During login: AuthenticationManager calls this to load the user,
     *      then compares the provided password against the stored BCrypt hash.
     *   2. During JWT validation: JwtAuthenticationFilter calls this after
     *      extracting the email from the token to rebuild the security context.
     *
     * The returned UserDetails is Spring Security's own User builder (different from our entity).
     * We map:
     *   user.email        → username
     *   user.passwordHash → password (BCrypt hash — Spring Security compares with PasswordEncoder)
     *   user.role         → authority "ROLE_OWNER" / "ROLE_STARTUP" / "ROLE_FLOOR_MANAGER"
     *
     * Spring Security convention: roles must be prefixed with "ROLE_" when using hasRole().
     * e.g., hasRole("OWNER") checks for authority "ROLE_OWNER"
     *
     * @param email The email address of the user to load
     * @throws UsernameNotFoundException if no user exists with the given email
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No user found with email: " + email
                ));

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
                .build();
    }
}
