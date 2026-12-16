package com.mediqueue.mediqueue.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-for-mediqueue-jwt-service-0123456789";

    private JwtService service(long expirationMs) {
        return new JwtService(SECRET, expirationMs, "mediqueue");
    }

    private User sampleUser() {
        User user = new User();
        user.setId(7L);
        user.setEmail("asha.rao@example.com");
        user.setFullName("Asha Rao");
        user.setRole(Role.PATIENT);
        return user;
    }

    @Test
    void generatesTokenWithExpectedClaims() {
        JwtService jwtService = service(900_000);

        String token = jwtService.generateToken(sampleUser());
        Claims claims = jwtService.parseClaims(token);

        assertThat(claims.getSubject()).isEqualTo("asha.rao@example.com");
        assertThat(((Number) claims.get("uid")).longValue()).isEqualTo(7L);
        assertThat(claims.get("role", String.class)).isEqualTo("PATIENT");
        assertThat(claims.get("name", String.class)).isEqualTo("Asha Rao");
        assertThat(claims.getIssuer()).isEqualTo("mediqueue");
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(jwtService.isValid(token)).isTrue();
    }

    @Test
    void tokensAreUniquePerGeneration() {
        JwtService jwtService = service(900_000);

        String first = jwtService.generateToken(sampleUser());
        String second = jwtService.generateToken(sampleUser());

        assertThat(jwtService.parseClaims(first).getId()).isNotEqualTo(jwtService.parseClaims(second).getId());
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwtService = service(-5_000);
        String token = jwtService.generateToken(sampleUser());

        assertThat(jwtService.isValid(token)).isFalse();
        assertThatThrownBy(() -> jwtService.parseClaims(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwtService = service(900_000);
        String token = jwtService.generateToken(sampleUser());
        // Flip a character inside the signature; its final character carries base64 padding bits.
        int index = token.length() - 5;
        char original = token.charAt(index);
        String tampered = token.substring(0, index) + (original == 'a' ? 'b' : 'a') + token.substring(index + 1);

        assertThat(jwtService.isValid(tampered)).isFalse();
    }

    @Test
    void tokenSignedWithDifferentKeyIsRejected() {
        String token = service(900_000).generateToken(sampleUser());
        JwtService other = new JwtService("a-completely-different-secret-key-0123456789abcdef", 900_000, "mediqueue");

        assertThat(other.isValid(token)).isFalse();
    }

    @Test
    void tokenFromDifferentIssuerIsRejected() {
        String token = service(900_000).generateToken(sampleUser());
        JwtService other = new JwtService(SECRET, 900_000, "another-service");

        assertThat(other.isValid(token)).isFalse();
    }

    @Test
    void blankSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService("  ", 1000, "mediqueue"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void shortSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService("too-short", 1000, "mediqueue"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }
}
