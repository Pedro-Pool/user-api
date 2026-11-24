package com.user.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RsaKeyProviderTest {

    @Test
    @DisplayName("Should load matching RSA keys and validate their signature")
    void test_01() throws Exception{
        RsaKeyProvider provider = new RsaKeyProvider();

        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "src/test/resources/keys/jwt-private-test.pem",
                "src/test/resources/keys/jwt-public-test.pem"
        );

        PrivateKey privateKey = provider.jwtPrivateKey(properties);
        PublicKey publicKey = provider.jwtPublicKey(properties);

        byte[] message = "user-api-rsa-test".getBytes();

        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(message);

        byte[] signedMessage = signer.sign();

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(message);

        assertThat(verifier.verify(signedMessage)).isTrue();
    }
    @Test
    @DisplayName("Should reject mismatched RSA key pairs")
    void test_02() throws Exception {
        RsaKeyProvider provider = new RsaKeyProvider();

        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "src/test/resources/keys/jwt-private-test.pem",
                "src/test/resources/keys/jwt-public-test.pem"
        );

        PrivateKey privateKey = provider.jwtPrivateKey(properties);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);

        PublicKey differentPublicKey = generator.generateKeyPair().getPublic();

        assertThatThrownBy(() ->
                provider.rsaKeyPairValidator(
                        privateKey,
                        differentPublicKey
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("RSA public and private keys do not match");
    }
    @Test
    @DisplayName("Should reject RSA private keys smaller than 2048 bits")
    void test_03() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(1024);

        PrivateKey weakPrivateKey = generator.generateKeyPair().getPrivate();

        RsaKeyProvider provider = new RsaKeyProvider();

        assertThatThrownBy(() ->
                provider.validatePrivateKey(weakPrivateKey)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("RSA private key must have at least 2048 bits");
    }
    @Test
    @DisplayName("Should reject RSA public keys smaller than 2048 bits")
    void test_04() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(1024);

        PublicKey weakPublicKey = generator.generateKeyPair().getPublic();

        RsaKeyProvider provider = new RsaKeyProvider();

        assertThatThrownBy(() ->
                provider.validatePublicKey(weakPublicKey)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("RSA public key must have at least 2048 bits");
    }
    @Test
    @DisplayName("Should reject invalid RSA private key files")
    void test_05() {
        RsaKeyProvider provider = new RsaKeyProvider();

        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "src/test/resources/keys/invalid-private.pem",
                "src/test/resources/keys/jwt-public-test.pem"
        );

        assertThatThrownBy(() -> provider.jwtPrivateKey(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unable to load RSA private key");
    }
}
