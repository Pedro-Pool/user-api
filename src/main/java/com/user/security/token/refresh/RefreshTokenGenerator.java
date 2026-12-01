package com.user.security.token.refresh;


import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class RefreshTokenGenerator {

    private static final int TOKEN_BYTE_LENGTH = 32;

    private final SecureRandom secureRandom;

    public RefreshTokenGenerator(){
        this(new SecureRandom());
    }

    public RefreshTokenGenerator(SecureRandom secureRandom) {
        this.secureRandom = secureRandom;
    }

    public String generate(){
        byte[] radomBytes = new byte[TOKEN_BYTE_LENGTH];

        secureRandom.nextBytes(radomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(radomBytes);
    }

    public byte[] hash(String rawToken){
        if (rawToken == null || rawToken.isBlank()){
            throw new IllegalArgumentException("Refresh token must not be null or blank");
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return digest.digest(Base64.getUrlDecoder().decode(rawToken));
        } catch (IllegalArgumentException exception){
            throw new IllegalArgumentException("Refresh token has an invalid format", exception);
        } catch (NoSuchAlgorithmException exception){
            throw new IllegalStateException("SHA-256 algorithm is not available");
        }
    }
}
