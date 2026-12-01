package com.user.security.token.jwt;

import com.user.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    private static final Instant FIXED_INSTANT =
            Instant.parse("2026-11-23T12:00:00Z");

    private static final String KEY_ID = "jwt-test-key-1";

    private JwtTokenService jwtTokenService;
    private PublicKey publicKey;

    private UUID userId;
    private UUID sessionId;

    @BeforeEach
    void setUp() throws Exception {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                KEY_ID,
                "src/test/resources/keys/jwt-private-test.pem",
                "src/test/resources/keys/jwt-public-test.pem"
        );

        PrivateKey privateKey = loadPrivateKey(
                properties.privateKeyPath()
        );

        publicKey = loadPublicKey(properties.publicKeyPath());

        Clock clock = Clock.fixed(
                FIXED_INSTANT,
                ZoneOffset.UTC
        );

        jwtTokenService = new JwtTokenService(
                properties,
                privateKey,
                clock
        );

        userId = UUID.randomUUID();
        sessionId = UUID.randomUUID();
    }
    @Test
    @DisplayName("Should generate a valid access token")
    void test_01() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        assertThat(token).isNotBlank();
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    @DisplayName("Should sign access token using RS256")
    void test_02() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Jws<Claims> parsedToken = parseToken(token);

        assertThat(parsedToken.getHeader().getAlgorithm())
                .isEqualTo("RS256");
    }

    @Test
    @DisplayName("Should include the configured key ID in JWT header")
    void test_03() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Jws<Claims> parsedToken = parseToken(token);

        assertThat(parsedToken.getHeader().getKeyId())
                .isEqualTo(KEY_ID);
    }

    @Test
    @DisplayName("Should include user UUID in subject claim")
    void test_04() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Claims claims = parseToken(token).getPayload();

        assertThat(claims.getSubject())
                .isEqualTo(userId.toString());
    }

    @Test
    @DisplayName("Should include session UUID in sid claim")
    void test_05() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Claims claims = parseToken(token).getPayload();

        assertThat(claims.get("sid", String.class))
                .isEqualTo(sessionId.toString());
    }

    @Test
    @DisplayName("Should generate a unique JWT ID for each access token")
    void test_06() {
        String firstToken = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        String secondToken = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        String firstJti = parseToken(firstToken)
                .getPayload()
                .getId();

        String secondJti = parseToken(secondToken)
                .getPayload()
                .getId();

        assertThat(firstJti).isNotBlank();
        assertThat(secondJti).isNotBlank();
        assertThat(firstJti).isNotEqualTo(secondJti);
    }

    @Test
    @DisplayName("Should include issuer, audience and access token type")
    void test_07() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Claims claims = parseToken(token).getPayload();

        assertThat(claims.getIssuer())
                .isEqualTo("user-api");

        assertThat(claims.getAudience())
                .containsExactly("user-api");

        assertThat(claims.get("token_use", String.class))
                .isEqualTo("access");
    }

    @Test
    @DisplayName("Should set issued at and expiration exactly 15 minutes apart")
    void test_08() {
        String token = jwtTokenService.generateAccessToken(
                userId,
                sessionId
        );

        Claims claims = parseToken(token).getPayload();

        assertThat(claims.getIssuedAt())
                .isEqualTo(Date.from(FIXED_INSTANT));

        assertThat(claims.getExpiration())
                .isEqualTo(Date.from(FIXED_INSTANT.plusSeconds(900)));

        assertThat(
                claims.getExpiration().getTime()
                        - claims.getIssuedAt().getTime()
        ).isEqualTo(900_000L);
    }

    private Jws<Claims> parseToken(String token) {
        return Jwts.parser()
                .verifyWith(publicKey)
                .clock(() -> Date.from(FIXED_INSTANT))
                .build()
                .parseSignedClaims(token);
    }

    private PrivateKey loadPrivateKey(String path) throws Exception {
        String pem = Files.readString(Path.of(path));

        String content = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");

        byte[] keyBytes = Base64.getDecoder().decode(content);

        return KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
    }

    private PublicKey loadPublicKey(String path) throws Exception {
        String pem = Files.readString(Path.of(path));

        String content = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");

        byte[] keyBytes = Base64.getDecoder().decode(content);

        return KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(keyBytes));
    }
}
