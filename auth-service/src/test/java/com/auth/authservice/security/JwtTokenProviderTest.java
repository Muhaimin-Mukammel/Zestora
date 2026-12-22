package com.auth.authservice.security;

import com.auth.authservice.entities.User;
import com.auth.authservice.enums.Role;
import com.auth.authservice.enums.Status;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final long TEST_EXPIRATION_MS = 3600000L;

    private JwtTokenProvider jwtTokenProvider;
    private User user;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationDate", TEST_EXPIRATION_MS);

        user = new User("testUser@gmail.com", "testUser", "testPass", Role.USER, Status.ACTIVE);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
    }

    @Test
    void generateToken_shouldGenerateToken() {
        String token = jwtTokenProvider.generateToken(user);

        assertNotNull(token);
        assertEquals(3, token.split("\\.").length);

        SecretKey signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals(user.getId().toString(), claims.getSubject());
        assertEquals(user.getEmail(), claims.get("email", String.class));
        assertEquals(user.getUsername(), claims.get("username", String.class));
        assertEquals(user.getRole().name(), claims.get("role", String.class));
        assertNotNull(claims.getIssuedAt());
        assertTrue(claims.getExpiration().after(new Date()));
    }

    @Test
    void validateToken_shouldValidateToken() {
        String token = jwtTokenProvider.generateToken(user);
        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    void validateToken_shouldNotValidateTokenBecauseOfExpiredToken() {
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationDate", -100L);
        String token = jwtTokenProvider.generateToken(user);
        assertFalse(jwtTokenProvider.validateToken(token));
    }

    @Test
    void validateToken_shouldReturnFalseForInvalidToken() {
        String token = jwtTokenProvider.generateToken(user);

        char lastChar = token.charAt(token.length() - 1);
        char replaceChar = (lastChar == 'a') ? 'b' : 'c';
        String newToken = token.substring(0, token.length() - 1) + replaceChar;

        assertFalse(jwtTokenProvider.validateToken(newToken));
    }

    @Test
    void validateToken_shouldReturnFalseForNullOrMalformedToken() {
        assertFalse(jwtTokenProvider.validateToken(null));
        assertFalse(jwtTokenProvider.validateToken("not.a.jwt"));
    }
}
