package com.user.config;

import com.user.security.context.TenantContext;
import com.user.security.session.UserSessionValidationService;
import com.user.security.token.jwt.JwtTokenValidationException;
import com.user.security.token.jwt.JwtTokenValidator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@Import({
        SecurityConfig.class,
        SecurityConfigIntegrationTest.TestController.class
})
class SecurityConfigIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtTokenValidator jwtTokenValidator;

    @MockitoBean
    private UserSessionValidationService userSessionValidationService;

    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    @RestController
    static class TestController {

        @GetMapping("/actuator/health")
        String health() {
            return "OK";
        }

        @GetMapping("/test/protected")
        String protectedEndpoint() {
            return "Protected";
        }

        @GetMapping({
                "/test/tenant-context",
                "/api/organizations/{organizationId}/test/tenant-context"
        })
        String tenantContext() {
            return TenantContext.getOrganizationId() != null
                    ? TenantContext.getOrganizationId().toString()
                    : "NO_TENANT";
        }

        @GetMapping("/api/organizations/{organizationId}/test/failure")
        String failure() {
            throw new IllegalStateException("Unexpected controller failure");
        }

        @GetMapping("/api/organizations/{organizationId}/test/not-found")
        ResponseEntity<Void> notFound() {
            return ResponseEntity.notFound().build();
        }

        @GetMapping("/api/organizations/{organizationId}/test/security-context")
        String securityContext() {

            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();

            boolean authenticated = authentication != null
                    && authentication.isAuthenticated();

            UUID organizationId = TenantContext.getOrganizationId();

            return (authenticated ? "AUTHENTICATED" : "UNAUTHENTICATED")
                    + "|"
                    + (organizationId != null
                    ? organizationId
                    : "NO_TENANT");
        }

        @GetMapping("/api/organizations/{organizationId}/test/illegal-argument")
        String illegalArgument() {
            throw new IllegalArgumentException("Downstream processing error");
        }
    }

    private void mockValidJwt(String token) {

        @SuppressWarnings("unchecked")
        Jws<Claims> validatedToken = mock(Jws.class);

        Claims claims = mock(Claims.class);

        when(validatedToken.getPayload()).thenReturn(claims);
        when(claims.getSubject()).thenReturn(userId.toString());
        when(claims.get("sid", String.class)).thenReturn(sessionId.toString());

        when(jwtTokenValidator.validate(token))
                .thenReturn(validatedToken);

        when(userSessionValidationService.isActive(userId, sessionId))
                .thenReturn(true);
    }

    @Test
    @DisplayName("Should allow public endpoint without Jwt")
    void test_01() throws Exception {

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));

        verifyNoInteractions(jwtTokenValidator);
    }

    @Test
    @DisplayName("Should reject protected endpoint without Jwt")
    void test_02() throws Exception {

        mockMvc.perform(get("/test/protected"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(jwtTokenValidator);
    }

    @Test
    @DisplayName("Should reject protected endpoint with invalid Jwt")
    void test_03() throws Exception {

        String token = "invalid.jwt.token";

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException(
                        "Invalid JWT"
                ));

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        verify(jwtTokenValidator).validate(token);
    }

    @Test
    @DisplayName("Should allow protected endpoint with valid Jwt")
    void test_04() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        @SuppressWarnings("unchecked")
        Jws<Claims> validatedToken = mock(Jws.class);

        Claims claims = mock(Claims.class);

        when(validatedToken.getPayload()).thenReturn(claims);
        when(claims.getSubject()).thenReturn(userId.toString());
        when(claims.get("sid", String.class)).thenReturn(sessionId.toString());

        when(jwtTokenValidator.validate(token))
                .thenReturn(validatedToken);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("Protected"));

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should establish organization context with valid Jwt")
    void test_05() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(organizationId.toString()));

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should reject request without Jwt and keep tenant context unavailable")
    void test_06() throws Exception {

        UUID organizationId = UUID.randomUUID();

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                ))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verifyNoInteractions(jwtTokenValidator);
    }
    @Test
    @DisplayName("Should reject invalid Jwt without establishing tenant context")
    void test_07() throws Exception {

        String token = "invalid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException("Invalid JWT"));

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should clear tenant context after authenticated request")
    void test_08() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(organizationId.toString()));

        assertThat(TenantContext.getOrganizationId()).isNull();
    }
    @Test
    @DisplayName("Should isolate tenant context between different organization requests")
    void test_09() throws Exception {

        String token = "valid.jwt.token";

        UUID firstOrganizationId = UUID.randomUUID();
        UUID secondOrganizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + firstOrganizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(firstOrganizationId.toString()));

        assertThat(TenantContext.getOrganizationId()).isNull();

        mockMvc.perform(get(
                        "/api/organizations/" + secondOrganizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(secondOrganizationId.toString()));

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator, times(2)).validate(token);
    }
    @Test
    @DisplayName("Should allow authenticated request outside organization route")
    void test_10() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should not establish tenant context for common authenticated route")
    void test_11() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("Protected"));

        assertThat(TenantContext.getOrganizationId()).isNull();
    }
    @Test
    @DisplayName("Should clear previous tenant context before processing common route")
    void test_12() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        UUID previousOrganizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(previousOrganizationId);

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        assertThat(TenantContext.getOrganizationId()).isNull();
    }
    @Test
    @DisplayName("Should keep tenant context unavailable across consecutive common requests")
    void test_13() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        assertThat(TenantContext.getOrganizationId()).isNull();

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator, times(2)).validate(token);
    }
    @Test
    @DisplayName("Should ignore routes with similar organization prefix")
    void test_14() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        mockMvc.perform(get("/api/organizations-extra/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(TenantContext.getOrganizationId()).isNull();
    }
    @Test
    @DisplayName("Should clear tenant context when controller throws exception")
    void test_15() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        assertThatThrownBy(() ->
                mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/failure"
                )
                        .header("Authorization", "Bearer " + token))
        ).isInstanceOf(ServletException.class);

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should clear tenant context when endpoint returns not found")
    void test_16() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/not-found"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should reject invalid organization UUID and keep tenant context clear")
    void test_17() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/invalid-uuid/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should clear tenant context between organization and common requests")
    void test_18() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(organizationId.toString()));

        assertThat(TenantContext.getOrganizationId()).isNull();

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator, times(2)).validate(token);
    }
    @Test
    @DisplayName("Should establish new tenant context after request without organization")
    void test_19() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get("/test/tenant-context")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("NO_TENANT"));

        assertThat(TenantContext.getOrganizationId()).isNull();

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/tenant-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(organizationId.toString()));

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator, times(2)).validate(token);
    }
    @Test
    @DisplayName("Should validate Jwt before establishing tenant context")
    void test_20() throws Exception {

        String token = "valid.jwt.token";

        mockValidJwt(token);
        UUID organizationId = UUID.randomUUID();

        @SuppressWarnings("unchecked")
        Jws<Claims> validatedToken = mock(Jws.class);

        Claims claims = mock(Claims.class);

        when(validatedToken.getPayload()).thenReturn(claims);
        when(claims.getSubject()).thenReturn(userId.toString());
        when(claims.get("sid", String.class)).thenReturn(sessionId.toString());

        when(jwtTokenValidator.validate(token))
                .thenAnswer(invocation -> {
                    assertThat(TenantContext.getOrganizationId()).isNull();
                    return validatedToken;
                });

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        "AUTHENTICATED|" + organizationId
                ));

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should provide authentication and tenant context inside controller")
    void test_21() throws Exception {

        String token = "valid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        "AUTHENTICATED|" + organizationId
                ));

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should reject invalid authentication before reaching controller")
    void test_22() throws Exception {

        String token = "invalid.jwt.token";
        UUID organizationId = UUID.randomUUID();

        when(jwtTokenValidator.validate(token))
                .thenThrow(new JwtTokenValidationException("Invalid JWT"));

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should reject authorization header with unsupported scheme")
    void test_23() throws Exception {

        UUID organizationId = UUID.randomUUID();

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Basic credentials"))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verifyNoInteractions(jwtTokenValidator);
    }
    @Test
    @DisplayName("Should reject empty Bearer token")
    void test_24() throws Exception {

        UUID organizationId = UUID.randomUUID();

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verifyNoInteractions(jwtTokenValidator);
    }
    @Test
    @DisplayName("Should propagate IllegalArgumentException from downstream processing without returning 401")
    void test_25() throws Exception {
        UUID organizationId = UUID.randomUUID();
        String token = "valid.jwt.token";

        mockValidJwt(token);

        assertThrows(
                ServletException.class,
                () -> mockMvc.perform(
                        get("/api/organizations/{organizationId}/test/illegal-argument", organizationId)
                                .header("Authorization", "Bearer " + token)
                )
        );

        verify(jwtTokenValidator).validate(token);
    }
    @Test
    @DisplayName("Should reject valid Jwt when session is revoked")
    void test_26() throws Exception {

        String token = "revoked-session.jwt.token";
        UUID organizationId = UUID.randomUUID();

        mockValidJwt(token);

        when(userSessionValidationService.isActive(userId, sessionId))
                .thenReturn(false);

        mockMvc.perform(get(
                        "/api/organizations/" + organizationId + "/test/security-context"
                )
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        assertThat(TenantContext.getOrganizationId()).isNull();

        verify(jwtTokenValidator).validate(token);

        verify(userSessionValidationService)
                .isActive(userId, sessionId);
    }
}
