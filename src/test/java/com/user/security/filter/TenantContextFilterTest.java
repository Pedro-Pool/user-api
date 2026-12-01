package com.user.security.filter;

import com.user.security.context.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;

class TenantContextFilterTest {

    private TenantContextFilter tenantContextFilter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        tenantContextFilter = new TenantContextFilter();

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();

        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }
    

    @Test
    @DisplayName("Should establish organization context with valid UUID")
    void test_01() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId + "/members"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
        );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isEqualTo(organizationId);

        assertThat(response.getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("Should process request without organization context")
    void test_02() throws ServletException, IOException {
        request.setRequestURI("/api/profile");

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
        );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isNull();

        assertThat(response.getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("Should extract organization ID with multiple trailing path segments")
    void test_03() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId +
                        "/members/123/roles"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
        );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isEqualTo(organizationId);
    }

    @Test
    @DisplayName("Should clear previous organization context before processing request")
    void test_04() throws ServletException, IOException {
        UUID previousOrganizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(previousOrganizationId);

        request.setRequestURI("/api/profile");

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>(previousOrganizationId);

        FilterChain chain = (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
        );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isNull();
    }

    @Test
    @DisplayName("Should make organization context available during filter chain execution")
    void test_05() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId + "/members"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) -> {
                    UUID currentOrganizationId =
                            TenantContext.getOrganizationId();

                    capturedOrganizationId.set(currentOrganizationId);
                };

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isEqualTo(organizationId);
    }
    @Test
    @DisplayName("Should reject invalid organization UUID")
    void test_06() throws ServletException, IOException {
        request.setRequestURI("/api/organizations/invalid-uuid/members");

        AtomicBoolean filterChainExecuted = new AtomicBoolean(false);

        FilterChain chain = (servletRequest, servletResponse) ->
                filterChainExecuted.set(true);

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST);

        assertThat(filterChainExecuted.get())
                .isFalse();

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should reject malformed organization UUID")
    void test_07() throws ServletException, IOException {
        request.setRequestURI("/api/organizations/12345/members");

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) -> fail("FilterChain should not execute")
        );

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST);
    }
    @Test
    @DisplayName("Should not execute FilterChain when organization UUID is invalid")
    void test_08() throws ServletException, IOException {
        request.setRequestURI("/api/organizations/not-a-uuid");

        AtomicBoolean filterChainExecuted = new AtomicBoolean(false);

        FilterChain chain = (servletRequest, servletResponse) ->
                filterChainExecuted.set(true);

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(filterChainExecuted.get())
                .isFalse();

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST);
    }
    @Test
    @DisplayName("Should accept organization UUID with uppercase letters")
    void test_09() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        String uppercaseUuid = organizationId.toString().toUpperCase();

        request.setRequestURI(
                "/api/organizations/" + uppercaseUuid + "/members"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                capturedOrganizationId.set(
                        TenantContext.getOrganizationId()
                );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isEqualTo(organizationId);

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_OK);
    }
    @Test
    @DisplayName("Should accept organization UUID without additional path segments")
    void test_10() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                capturedOrganizationId.set(
                        TenantContext.getOrganizationId()
                );

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(capturedOrganizationId.get())
                .isEqualTo(organizationId);

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_OK);
    }
    @Test
    @DisplayName("Should clear organization context after successful filter execution")
    void test_11() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId + "/members"
        );

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        assertThat(TenantContext.getOrganizationId())
                                .isEqualTo(organizationId)
        );

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should clear organization context when filter chain throws exception")
    void test_12() {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId + "/members"
        );

        assertThatThrownBy(() ->
                tenantContextFilter.doFilter(
                        request,
                        response,
                        (servletRequest, servletResponse) -> {
                            assertThat(TenantContext.getOrganizationId())
                                    .isEqualTo(organizationId);

                            throw new ServletException("Filter chain failure");
                        }
                )
        ).isInstanceOf(ServletException.class)
                .hasMessage("Filter chain failure");

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should replace previous organization context")
    void test_13() throws ServletException, IOException {
        UUID previousOrganizationId = UUID.randomUUID();
        UUID newOrganizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(previousOrganizationId);

        request.setRequestURI(
                "/api/organizations/" + newOrganizationId + "/members"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
                        )
        );

        assertThat(capturedOrganizationId.get())
                .isEqualTo(newOrganizationId);

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should keep organization context clear when UUID is invalid")
    void test_14() throws ServletException, IOException {
        TenantContext.setOrganizationId(UUID.randomUUID());

        request.setRequestURI(
                "/api/organizations/invalid-uuid/members"
        );

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        fail("FilterChain should not execute")
        );

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST);

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should clear organization context when runtime exception occurs")
    void test_15() {
        UUID organizationId = UUID.randomUUID();

        request.setRequestURI(
                "/api/organizations/" + organizationId + "/members"
        );

        assertThatThrownBy(() ->
                tenantContextFilter.doFilter(
                        request,
                        response,
                        (servletRequest, servletResponse) -> {
                            throw new IllegalStateException("Unexpected failure");
                        }
                )
        ).isInstanceOf(IllegalStateException.class)
                .hasMessage("Unexpected failure");

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }
    @Test
    @DisplayName("Should not establish organization context for unrelated routes")
    void test_16() throws ServletException, IOException {
        request.setRequestURI("/api/users/profile");

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
                        )
        );

        assertThat(capturedOrganizationId.get()).isNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }
    @Test
    @DisplayName("Should not establish organization context without trailing slash")
    void test_17() throws ServletException, IOException {
        request.setRequestURI("/api/organizations");

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
                        )
        );

        assertThat(capturedOrganizationId.get()).isNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }
    @Test
    @DisplayName("Should extract organization UUID when application has context path")
    void test_18() throws ServletException, IOException {
        UUID organizationId = UUID.randomUUID();

        request.setContextPath("/user-api");
        request.setRequestURI(
                "/user-api/api/organizations/" + organizationId + "/members"
        );

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
                        )
        );

        assertThat(capturedOrganizationId.get()).isEqualTo(organizationId);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }
    @Test
    @DisplayName("Should reject empty organization UUID")
    void test_19() throws ServletException, IOException {
        request.setRequestURI("/api/organizations//members");

        AtomicBoolean filterChainExecuted = new AtomicBoolean(false);

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        filterChainExecuted.set(true)
        );

        assertThat(response.getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST);

        assertThat(filterChainExecuted.get()).isFalse();
        assertThat(TenantContext.getOrganizationId()).isNull();
    }
    @Test
    @DisplayName("Should ignore routes with similar but different organization prefix")
    void test_20() throws ServletException, IOException {
        request.setRequestURI("/api/organizations-extra/12345");

        AtomicReference<UUID> capturedOrganizationId =
                new AtomicReference<>();

        tenantContextFilter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) ->
                        capturedOrganizationId.set(
                                TenantContext.getOrganizationId()
                        )
        );

        assertThat(capturedOrganizationId.get()).isNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }
}
