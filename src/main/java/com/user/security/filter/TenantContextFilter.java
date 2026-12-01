package com.user.security.filter;

import com.user.security.context.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

public class TenantContextFilter extends OncePerRequestFilter {

    private static final String ORGANIZATION_PATH = "/api/organizations/";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );

    @Override
    protected void doFilterInternal
            (HttpServletRequest request,
             HttpServletResponse response,
             FilterChain filterChain) throws ServletException, IOException {
        TenantContext.clear();

        try {
            String requestPath = request.getRequestURI()
                    .substring(request.getContextPath().length());

            if (requestPath.startsWith(ORGANIZATION_PATH)) {
                String remainingPath = requestPath.substring(ORGANIZATION_PATH.length());

                String organizationIdValue = remainingPath.split("/",2)[0];

                if (!UUID_PATTERN.matcher(organizationIdValue).matches()){
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }

                UUID organizationId = UUID.fromString(organizationIdValue);

                TenantContext.setOrganizationId(organizationId);
            }

            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
