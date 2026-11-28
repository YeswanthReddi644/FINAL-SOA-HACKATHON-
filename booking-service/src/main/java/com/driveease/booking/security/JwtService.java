package com.driveease.booking.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMinutes;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration-minutes:60}") long expirationMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
    }

    public String generate(Long userId, String username, String role) {
        return generate(userId, username, role, expirationMinutes);
    }

    public String generate(Long userId, String username, String role, long validMinutes) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(username)
                .claim("uid", userId)
                .claim("role", role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + validMinutes * 60_000))
                .signWith(key)
                .compact();
    }

    /** Short-lived machine token used for service-to-service calls (role SERVICE). */
    public String generateServiceToken() {
        return generate(0L, "booking-service", "SERVICE", 5);
    }

    /** Throws {@link io.jsonwebtoken.JwtException} if the token is invalid or expired. */
    public AuthUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        Number uid = (Number) c.get("uid");
        return new AuthUser(uid == null ? null : uid.longValue(), c.getSubject(), (String) c.get("role"));
    }
}
