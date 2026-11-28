package com.driveease.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.hamcrest.Matchers.not;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "spring.cloud.discovery.enabled=false"})
class GatewaySecurityTest {

    @Autowired WebTestClient web;
    @Value("${jwt.secret}") String secret;

    private String token(long validForMillis, String signingSecret) {
        SecretKey key = Keys.hmacShaKeyFor(signingSecret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();
        return Jwts.builder().subject("alice").claim("uid", 2).claim("role", "CUSTOMER")
                .issuedAt(new Date(now - 10_000)).expiration(new Date(now + validForMillis))
                .signWith(key).compact();
    }

    @Test
    void requestWithoutTokenIsRejectedAtTheEdge() {
        web.get().uri("/api/vehicles").exchange().expectStatus().isUnauthorized();
        web.get().uri("/api/bookings").exchange().expectStatus().isUnauthorized();
        web.get().uri("/api/users/me").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void malformedExpiredAndForgedTokensAreRejected() {
        web.get().uri("/api/vehicles").header("Authorization", "Bearer garbage").exchange()
                .expectStatus().isUnauthorized();
        web.get().uri("/api/vehicles").header("Authorization", "Bearer " + token(-5_000, secret)).exchange()
                .expectStatus().isUnauthorized();
        web.get().uri("/api/vehicles")
                .header("Authorization", "Bearer " + token(60_000, "a-completely-different-secret-key-0123456789abcdef"))
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void validTokenPassesTheFilter() {
        // No downstream instances exist in this test, so the gateway can't complete the call (503),
        // but the important point is that the JWT filter let the request through.
        web.get().uri("/api/vehicles").header("Authorization", "Bearer " + token(60_000, secret)).exchange()
                .expectStatus().value(not(401));
    }

    @Test
    void loginAndRegisterArePublic() {
        web.post().uri("/api/auth/login").exchange()
                .expectStatus().value(not(401));
        web.post().uri("/api/auth/register").exchange()
                .expectStatus().value(not(401));
    }
}
