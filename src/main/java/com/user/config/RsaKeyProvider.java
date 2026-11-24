package com.user.config;

import org.bouncycastle.crypto.generators.RSAKeyPairGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Configuration
public class RsaKeyProvider {

    private static final int MINIMUM_KEY_SIZE = 2048;

    @Bean
    public PrivateKey jwtPrivateKey(JwtProperties properties) throws Exception{
        try {
            String pem = Files.readString(
                    Path.of(properties.privateKeyPath())
            );

            String content = pem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");

            byte[] keyBytes = Base64.getDecoder().decode(content);

            PrivateKey privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));

            validatePrivateKey(privateKey);

            return privateKey;
        } catch (Exception exception){
            throw new IllegalStateException("Unable to load RSA private key", exception);
        }
    }

    @Bean
    public PublicKey jwtPublicKey(JwtProperties properties) throws Exception{
        try {
            String pem = Files.readString(
                    Path.of(properties.publicKeyPath())
            );

            String content = pem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");

            byte[] keyBytes = Base64.getDecoder().decode(content);

            PublicKey publicKey = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));

            validatePublicKey(publicKey);

            return publicKey;
        } catch (Exception exception){
            throw new IllegalStateException("Unable to load RSA public key");
        }
    }

    void validatePrivateKey(PrivateKey privateKey){
        if (!(privateKey instanceof RSAPrivateKey rsaPrivateKey)){
            throw new IllegalStateException("Private ket must use RSA");
        }

        if (rsaPrivateKey.getModulus().bitLength() < MINIMUM_KEY_SIZE){
            throw new IllegalStateException("RSA private key must have at least 2048 bits");
        }
    }
    void validatePublicKey(PublicKey publicKey){
        if (!(publicKey instanceof RSAPublicKey rsaPublicKey)){
            throw new IllegalStateException("Public ket must use RSA");
        }

        if (rsaPublicKey.getModulus().bitLength() < MINIMUM_KEY_SIZE){
            throw new IllegalStateException("RSA public key must have at least 2048 bits");
        }
    }

    @Bean
    public RsaKeyPairValidator rsaKeyPairValidator(PrivateKey jwtPrivateKey, PublicKey jwtPublicKey){
        return new RsaKeyPairValidator(jwtPrivateKey, jwtPublicKey);
    }

    public static class RsaKeyPairValidator {
        public RsaKeyPairValidator(PrivateKey privateKey, PublicKey publicKey) {
            if (!(privateKey instanceof RSAPrivateKey rsaPrivateKey)
            || !(publicKey instanceof RSAPublicKey rsaPublicKey)
            || !rsaPrivateKey.getModulus().equals(rsaPublicKey.getModulus())){
                throw new IllegalStateException("RSA public and private keys do not match");
            }

            try {
                byte[] challenge = "user-api-key-validation"
                        .getBytes(StandardCharsets.UTF_8);

                Signature signer = Signature.getInstance("SHA256withRSA");
                signer.initSign(privateKey);
                signer.update(challenge);

                byte[] signature = signer.sign();

                Signature verifier = Signature.getInstance("SHA256withRSA");
                verifier.initVerify(publicKey);
                verifier.update(challenge);

                if (!verifier.verify(signature)){
                    throw new IllegalStateException("RSA public and private keys do not match");
                }
            }catch (IllegalStateException exception){
                throw exception;
            }catch (Exception exception){
                throw new IllegalStateException("Unable to validate RSA key pair", exception);
            }
        }
    }
}
