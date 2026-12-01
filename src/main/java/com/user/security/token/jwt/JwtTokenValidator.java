package com.user.security.token.jwt;

import com.user.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.PublicKey;
import java.time.Clock;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenValidator {

    private final JwtProperties properties;
    private final PublicKey publicKey;
    private final Clock clock;

    @Autowired
    public JwtTokenValidator(JwtProperties properties, PublicKey publicKey) {
        this(properties, publicKey, Clock.systemUTC());
    }

    public JwtTokenValidator(JwtProperties properties, PublicKey publicKey, Clock clock) {
        this.properties = properties;
        this.publicKey = publicKey;
        this.clock = clock;
    }

    public Jws<Claims> validate(String token){
        try {
            if (token == null || token.isBlank()){
                throw new JwtTokenValidationException("JWT must not be empty");
            }

            Jws<Claims> parsedToken = Jwts.parser()
                    .verifyWith(publicKey)
                    .requireIssuer(properties.issuer())
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token);

            validateAlgorithm(parsedToken);
            validateKeyId(parsedToken);
            validateClaims(parsedToken.getPayload());
            validateAudience(parsedToken.getPayload());

            return parsedToken;
        } catch (JwtTokenValidationException exception){
            throw exception;
        } catch (Exception exception){
            throw new JwtTokenValidationException("Invalid or expired JWT", exception);
        }
    }

    private void validateAlgorithm(Jws<Claims> token){
        if (!"RS256".equals(token.getHeader().getAlgorithm())){
            throw new JwtTokenValidationException("JWT algorithm is not allowed");
        }
    }
    private void validateKeyId(Jws<Claims> token){
        String keyId = token.getHeader().getKeyId();

        if (keyId == null || !properties.keyId().equals(keyId)){
            throw new JwtTokenValidationException("JWT key ID is invalid");
        }
    }
    private void validateClaims(Claims claims){
        if (!"access".equals(claims.get("token_use", String.class))){
            throw new JwtTokenValidationException("JWT is not an access token");
        }

        validateUuid(claims.getSubject(), "subject");
        validateUuid(claims.get("sid", String.class), "session ID");
        validateUuid(claims.getId(), "JWT ID");
    }
    private void validateUuid(String value, String claimName){
        if (value == null || value.isBlank()){
            throw new JwtTokenValidationException("JWT claim is missing: " + claimName);
        }

        try {
            UUID.fromString(value);
        }catch (IllegalArgumentException exception){
            throw new JwtTokenValidationException("JWT claim is not a valid UUID: " + claimName, exception);
        }
    }
    private void validateAudience(Claims claims){
        if (claims.getAudience() == null
        || !claims.getAudience().containsAll(properties.audience())){
            throw new JwtTokenValidationException("JWT audience is invalid");
        }
    }
}
