package com.user.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RsaKeyGeneratorTest {

    @Test
    void generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(3072);

        KeyPair keyPair = generator.generateKeyPair();

        Path directory = Path.of("src/test/resources/keys");
        Files.createDirectories(directory);

        String privatePem = """
                -----BEGIN PRIVATE KEY-----
                %s
                -----END PRIVATE KEY-----
                """.formatted(
                Base64.getMimeEncoder(64, new byte[]{'\n'})
                        .encodeToString(keyPair.getPrivate().getEncoded())
        );

        String publicPem = """
                -----BEGIN PUBLIC KEY-----
                %s
                -----END PUBLIC KEY-----
                """.formatted(
                Base64.getMimeEncoder(64, new byte[]{'\n'})
                        .encodeToString(keyPair.getPublic().getEncoded())
        );

        Files.writeString(directory.resolve("jwt-private-test.pem"), privatePem);
        Files.writeString(directory.resolve("jwt-public-test.pem"), publicPem);

        assertTrue(Files.exists(directory.resolve("jwt-private-test.pem")));
        assertTrue(Files.exists(directory.resolve("jwt-public-test.pem")));
    }
}