package com.its.backend.security;

import com.its.backend.enums.Role;
import com.its.backend.model.User;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-definitely-longer-than-32-bytes";

    private User user() {
        User u = User.builder().name("Test").email("t@example.com").role(Role.CLIENT).status(true).build();
        u.setId(UUID.randomUUID());
        return u;
    }

    @Test
    void refusesToStartWithShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 1000));
    }

    @Test
    void tokenRoundTripReturnsSameUserId() {
        JwtService service = new JwtService(SECRET, 60_000);
        User u = user();
        String token = service.generateToken(u);
        assertEquals(u.getId(), service.parseUserId(token).orElseThrow());
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService service = new JwtService(SECRET, 60_000);
        String token = service.generateToken(user());
        assertTrue(service.parseUserId(token + "x").isEmpty());
        assertTrue(service.parseUserId("not-a-jwt").isEmpty());
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = new JwtService(SECRET, 60_000).generateToken(user());
        JwtService other = new JwtService("another-secret-that-is-also-longer-than-32-bytes", 60_000);
        assertTrue(other.parseUserId(token).isEmpty());
    }

    @Test
    void expiredTokenIsRejected() throws InterruptedException {
        JwtService service = new JwtService(SECRET, 1);
        String token = service.generateToken(user());
        Thread.sleep(50);
        assertTrue(service.parseUserId(token).isEmpty());
    }
}
