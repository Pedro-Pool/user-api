package com.user.security.token.jwt;

import com.user.config.JwtProperties;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.PrivateKey;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtTokenService {

    private final JwtProperties properties;
    private final PrivateKey privateKey;
    private final Clock clock;

    @Autowired
    public JwtTokenService(JwtProperties properties, PrivateKey privateKey) {
        this(properties, privateKey, Clock.systemUTC());
    }

    public JwtTokenService(JwtProperties properties, PrivateKey privateKey, Clock clock) {
        this.properties = properties;
        this.privateKey = privateKey;
        this.clock = clock;
    }

    public String generateAccessToken(UUID userId, UUID sessionId){
        Instant now = Instant.now(clock);
        Instant expiration = now.plusSeconds(
                properties.accessTokenExpiration()
        );

        return Jwts.builder()
                .header()
                    .keyId(properties.keyId())
                    .and()
                .subject(userId.toString())
                .claim("sid", sessionId.toString())
                .claim("jti", UUID.randomUUID().toString())
                .claim("token_use", "access")
                .issuer(properties.issuer())
                .audience()
                    .add(properties.audience())
                    .and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }
}
