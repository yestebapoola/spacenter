package com.spacentra.backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * JwtService — Core JWT utility for token generation and validation.
 *
 * A JSON Web Token (JWT) consists of three Base64URL-encoded parts separated by dots:
 *   HEADER.PAYLOAD.SIGNATURE
 *
 * HEADER:    { "alg": "HS256", "typ": "JWT" }
 * PAYLOAD:   { "sub": "alice@example.com", "role": "OWNER", "iat": 1700000000, "exp": 1700086400 }
 * SIGNATURE: HMAC-SHA256(base64(header) + "." + base64(payload), secretKey)
 *
 * The SIGNATURE ensures that the token was issued by this server and has not been tampered with.
 *
 * jjwt 0.12.x API differences from 0.11.x:
 *   - Jwts.parserBuilder() → Jwts.parser()
 *   - .setSubject()        → .subject()
 *   - .setExpiration()     → .expiration()
 *   - .setIssuedAt()       → .issuedAt()
 *   - signWith(key, alg)   → signWith(key, Jwts.SIG.HS256)
 *   - parseClaimsJws()     → parseSignedClaims()
 *   - .getBody()           → .getPayload()
 *
 * @Service marks this class as a Spring-managed singleton bean.
 * @Value injects values from application.properties at startup.
 */
@Service
public class JwtService {

    /**
     * Secret key for signing tokens — read from application.properties (jwt.secret).
     * This is a Base64-encoded string. When decoded, it must be ≥ 256 bits for HS256.
     */
    @Value("${jwt.secret}")
    private String secretKey;

    /**
     * Token validity window in milliseconds — read from application.properties (jwt.expiration).
     * Default: 86400000 ms = 24 hours.
     */
    @Value("${jwt.expiration}")
    private long jwtExpiration;

    // ═══════════════════════════════════════════════════════════════════
    // PUBLIC API
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Extract the subject (email) from a JWT token.
     * Claims::getSubject is a method reference for Claims.getSubject().
     */
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Generic claim extractor using a Function resolver.
     * Enables extracting any field from the JWT payload in a type-safe way.
     *
     * Example: extractClaim(token, claims -> claims.get("role", String.class))
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Generate a JWT token for a UserDetails object (no extra claims).
     * Used when we only need the subject (email) in the token.
     */
    public String generateToken(UserDetails userDetails) {
        return generateToken(new HashMap<>(), userDetails);
    }

    /**
     * Generate a JWT token with additional custom claims.
     * Used to embed the role inside the token payload.
     *
     * @param extraClaims  Map of custom claims (e.g., {"role": "OWNER"})
     * @param userDetails  The authenticated user (email used as subject)
     * @return Signed JWT string
     */
    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        return Jwts.builder()
                .claims(extraClaims)                                          // add custom claims first
                .subject(userDetails.getUsername())                           // set "sub" = email
                .issuedAt(new Date(System.currentTimeMillis()))               // set "iat" = now
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration)) // set "exp"
                .signWith(getSignInKey(), Jwts.SIG.HS256)                     // sign with HMAC-SHA256
                .compact();                                                    // serialize to string
    }

    /**
     * Validate a token against a UserDetails object.
     * Checks:
     *   1. The token's subject matches the user's email (prevents token reuse across accounts)
     *   2. The token has not expired
     *
     * @return true if valid, false otherwise
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String email = extractEmail(token);
        return email.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    // ═══════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ═══════════════════════════════════════════════════════════════════

    /** Returns true if the token's expiration date is in the past. */
    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    /** Extracts the expiration Date from the token's "exp" claim. */
    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Parse the JWT and return all claims from the payload.
     * This step also VERIFIES the SIGNATURE — an invalid or tampered token
     * will throw a JwtException here.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())   // set the key for signature verification
                .build()
                .parseSignedClaims(token)     // parse and verify the token
                .getPayload();                // return the claims map
    }

    /**
     * Decode the Base64 secret from application.properties and create an HMAC-SHA key.
     * Keys.hmacShaKeyFor() validates that the key is long enough for HS256 (≥ 256 bits).
     */
    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
