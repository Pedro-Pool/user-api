package com.user.security.token.jwt;

import com.user.config.JwtProperties;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenValidatorTest {

    private static final Instant FIXED_INSTANT =
            Instant.parse("2026-11-23T12:00:00Z");

    private static final String ISSUER = "user-api";
    private static final String AUDIENCE = "user-api";
    private static final String KEY_ID = "jwt-test-key-1";

    private JwtProperties properties;
    private JwtTokenValidator validator;
    private PrivateKey privateKey;
    private PublicKey publicKey;

    private UUID userId;
    private UUID sessionId;

    @BeforeEach
    void setUp() throws Exception {
        properties = new JwtProperties(
                ISSUER,
                List.of(AUDIENCE),
                900,
                KEY_ID,
                "src/test/resources/keys/jwt-private-test.pem",
                "src/test/resources/keys/jwt-public-test.pem"
        );

        privateKey = loadPrivateKey(properties.privateKeyPath());
        publicKey = loadPublicKey(properties.publicKeyPath());

        validator = new JwtTokenValidator(
                properties,
                publicKey,
                Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)
        );

        userId = UUID.randomUUID();
        sessionId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should accept a valid access token")
    void test_01() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThat(validator.validate(token)).isNotNull();
    }

    @Test
    @DisplayName("Should reject a token with invalid signature")
    void test_02() throws Exception {
        PrivateKey differentPrivateKey = generateDifferentPrivateKey();

        String token = generateToken(
                differentPrivateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject an expired token")
    void test_03() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT.minusSeconds(1800),
                FIXED_INSTANT.minusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token with incorrect issuer")
    void test_04() {
        String token = generateToken(
                privateKey,
                "RS256",
                "another-issuer",
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token with incorrect audience")
    void test_05() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of("another-service"),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token with incorrect token_use")
    void test_06() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "refresh",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token without subject")
    void test_07() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                null,
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token without session ID")
    void test_08() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                null,
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token without JWT ID")
    void test_09() {
        String token = generateToken(
                privateKey,
                "RS256",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                null,
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a token signed with an algorithm other than RS256")
    void test_10() {
        String token = generateToken(
                privateKey,
                "RS384",
                ISSUER,
                List.of(AUDIENCE),
                "access",
                userId.toString(),
                sessionId.toString(),
                UUID.randomUUID().toString(),
                FIXED_INSTANT,
                FIXED_INSTANT.plusSeconds(900),
                KEY_ID
        );

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    @Test
    @DisplayName("Should reject a malformed token")
    void test_11() {
        String token = "this.is.not-a-valid-jwt";

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOf(JwtTokenValidationException.class);
    }

    private String generateToken(
            PrivateKey signingKey,
            String algorithm,
            String issuer,
            List<String> audience,
            String tokenUse,
            String subject,
            String sessionId,
            String jwtId,
            Instant issuedAt,
            Instant expiration,
            String keyId
    ) {
        var builder = Jwts.builder()
                .header()
                .keyId(keyId)
                .and()
                .issuer(issuer)
                .claim("token_use", tokenUse)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiration));

        if (subject != null) {
            builder.subject(subject);
        }

        if (sessionId != null) {
            builder.claim("sid", sessionId);
        }

        if (jwtId != null) {
            builder.id(jwtId);
        }

        builder.audience().add(audience).and();

        return builder
                .signWith(
                        signingKey,
                        "RS256".equals(algorithm)
                                ? Jwts.SIG.RS256
                                : Jwts.SIG.RS384
                )
                .compact();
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

    private PrivateKey generateDifferentPrivateKey() throws Exception {
        var generator = java.security.KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair().getPrivate();
    }
}
