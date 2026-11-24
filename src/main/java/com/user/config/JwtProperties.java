package com.user.config;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(

        @NotBlank
        String issuer,

        @NotEmpty
        List<@NotBlank String> audience,

        @Positive
        long accessTokenExpiration,

        @NotBlank
        String keyId,

        @NotBlank
        String privateKeyPath,

        @NotBlank
        String publicKeyPath
) {
}
