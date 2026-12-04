package com.user.security.authentication;

import com.user.security.session.UserSessionValidationService;
import com.user.security.token.jwt.JwtTokenValidationException;
import com.user.security.token.jwt.JwtTokenValidator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenValidator jwtTokenValidator;
    private final AuthenticationEntryPoint authenticationEntryPoint;
    private final UserSessionValidationService userSessionValidationService;

    public JwtAuthenticationFilter(
            JwtTokenValidator jwtTokenValidator,
            AuthenticationEntryPoint authenticationEntryPoint,
            UserSessionValidationService userSessionValidationService) {

        this.jwtTokenValidator = jwtTokenValidator;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.userSessionValidationService = userSessionValidationService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException{

        String authorizationHeader = request.getHeader("Authorization");

        if (authorizationHeader == null){
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorizationHeader.startsWith("Bearer ")){
            reject(request, response);
            return;
        }

        String token = authorizationHeader.substring(7);

        if (token.isBlank()){
            reject(request, response);
            return;
        }

        AuthenticatedUser principal;

        try {
            Jws<Claims> validatedToken = jwtTokenValidator.validate(token);

            Claims claims = validatedToken.getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            UUID sessionId = UUID.fromString(claims.get("sid", String.class));

            if (!userSessionValidationService.isActive(userId, sessionId)){
                SecurityContextHolder.clearContext();
                reject(request, response);
                return;
            }

            principal = new AuthenticatedUser(userId, sessionId);

        } catch (JwtTokenValidationException | IllegalArgumentException exception){
            SecurityContextHolder.clearContext();
            reject(request, response);
            return;
        }
        UsernamePasswordAuthenticationToken authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        List.of()
                );

        authentication.setDetails(
                new WebAuthenticationDetailsSource().buildDetails(request)
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException{
        authenticationEntryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid bearer token")
        );
    }
}
