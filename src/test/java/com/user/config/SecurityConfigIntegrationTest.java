package com.user.config;

import com.user.security.JwtAuthenticationFilter;
import com.user.security.JwtTokenValidator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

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
                .thenThrow(new com.user.security.JwtTokenValidationException(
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
}
