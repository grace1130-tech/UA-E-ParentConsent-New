package edu.ua.parentconsent.security;

import edu.ua.parentconsent.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Generates and validates signed JWT access tokens containing user identity,
 * role, and tokenVersion for server-side logout invalidation.
 */
@Service
public class JwtService {

    private final AppProperties appProperties;

    public JwtService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String generateToken(CustomUserPrincipal principal) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + appProperties.getJwt().getExpirationMs());

        return Jwts.builder()
                .subject(principal.getUsername())
                .claim("uid", principal.getId())
                .claim("role", principal.getRole().name())
                .claim("tv", principal.getTokenVersion())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(resolveSigningKey())
                .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(resolveSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token, CustomUserPrincipal principal) {
        try {
            Claims claims = parseClaims(token);
            String subject = claims.getSubject();
            Number tokenVersionClaim = claims.get("tv", Number.class);
            Date expiration = claims.getExpiration();
            return subject != null
                    && subject.equalsIgnoreCase(principal.getUsername())
                    && tokenVersionClaim != null
                    && tokenVersionClaim.longValue() == principal.getTokenVersion()
                    && expiration != null
                    && expiration.after(new Date())
                    && principal.isEnabled()
                    && principal.isAccountNonLocked();
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    private SecretKey resolveSigningKey() {
        String secret = appProperties.getJwt().getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET environment variable is not configured");
        }
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret.trim());
        } catch (IllegalArgumentException ex) {
            keyBytes = secret.trim().getBytes(StandardCharsets.UTF_8);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 256 bits (32 bytes)");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
