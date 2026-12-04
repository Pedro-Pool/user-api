package com.user.security.authentication;

import com.user.security.session.UserSessionValidationService;
import com.user.security.token.jwt.JwtTokenValidationException;
import com.user.security.token.jwt.JwtTokenValidator;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.mock.web.MockFilterChain;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    private JwtTokenValidator jwtTokenValidator;
    private AuthenticationEntryPoint authenticationEntryPoint;
    private JwtAuthenticationFilter filter;
    private UserSessionValidationService userSessionValidationService;

    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        jwtTokenValidator = mock(JwtTokenValidator.class);
        authenticationEntryPoint = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        userSessionValidationService = mock(UserSessionValidationService.class);

        filter = new JwtAuthenticationFilter(
                jwtTokenValidator,
                authenticationEntryPoint,
                userSessionValidationService
        );

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should continue when authorization header is absent")
    void test_01() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());

        verifyNoInteractions(jwtTokenValidator);
    }

    @Test
    @DisplayName("Should authenticate when token is valid")
    void test_02() throws Exception {
        String token = "valid.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenReturn(createValidJws());

        when(userSessionValidationService.isActive(userId, sessionId))
                .thenReturn(true);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertTrue(authentication.isAuthenticated());
        assertInstanceOf(AuthenticatedUser.class, authentication.getPrincipal());

        AuthenticatedUser principal =
                (AuthenticatedUser) authentication.getPrincipal();

        assertEquals(userId, principal.userId());
        assertEquals(sessionId, principal.sessionId());

        assertNotNull(chain.getRequest());

        verify(jwtTokenValidator).validate(token);
    }

    @Test
    @DisplayName("Should return unauthorized when token is invalid")
    void test_03() throws Exception {
        String token = "invalid.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException("Invalid token"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Should return unauthorized when token is expired")
    void test_04() throws Exception {
        String token = "expired.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException("Expired token"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Should return unauthorized when bearer prefix is absent")
    void test_05() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "invalid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());

        verifyNoInteractions(jwtTokenValidator);
    }

    @Test
    @DisplayName("Should return unauthorized when bearer token is empty")
    void test_06() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer ");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());

        verifyNoInteractions(jwtTokenValidator);
    }

    @Test
    @DisplayName("Should clear security context when token validation fails")
    void test_07() throws Exception {
        String token = "invalid.jwt.token";

        SecurityContextHolder.getContext().setAuthentication(
                mock(Authentication.class)
        );

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException("Invalid token"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Should reject token when claims contain invalid UUID")
    void test_08() throws Exception {
        String token = "invalid-uuid.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenReturn(createJwsWithInvalidUuid());

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
    @Test
    @DisplayName("Should reject token when session is revoked")
    void test_09() throws Exception {
        String token = "valid.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenReturn(createValidJws());

        when(userSessionValidationService.isActive(userId, sessionId))
                .thenReturn(false);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();

        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(chain.getRequest());

        verify(userSessionValidationService).isActive(userId, sessionId);
    }


    private io.jsonwebtoken.Jws<io.jsonwebtoken.Claims> createValidJws() {
        return createJws(userId.toString(), sessionId.toString());
    }

    private io.jsonwebtoken.Jws<io.jsonwebtoken.Claims> createJwsWithInvalidUuid() {
        return createJws("invalid-user-id", sessionId.toString());
    }

    private io.jsonwebtoken.Jws<io.jsonwebtoken.Claims> createJws(
            String subject,
            String session
    ) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();

            Instant now = Instant.now();

            String token = Jwts.builder()
                    .subject(subject)
                    .claim("sid", session)
                    .claim("jti", UUID.randomUUID().toString())
                    .claim("token_use", "access")
                    .issuer("user-api")
                    .audience().add(List.of("user-api")).and()
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plusSeconds(900)))
                    .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                    .compact();

            return Jwts.parser()
                    .verifyWith(keyPair.getPublic())
                    .build()
                    .parseSignedClaims(token);

        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
