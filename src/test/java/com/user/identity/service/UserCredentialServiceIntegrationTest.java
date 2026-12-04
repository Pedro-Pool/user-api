package com.user.identity.service;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.entity.UserCredential;
import com.user.identity.exception.PasswordValidationException;
import com.user.identity.repository.UserCredentialRepository;
import com.user.identity.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class UserCredentialServiceIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private UserCredentialService userCredentialService;

    @Autowired
    private UserCredentialRepository userCredentialRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordService passwordService;

    private User createUser() {
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        return userRepository.saveAndFlush(user);
    }


    @Test
    @DisplayName("Should create and persist user credential")
    void test_01() {
        User user = createUser();
        String rawPassword = "StrongPassword123!";

        UserCredential credential =
                userCredentialService.createCredential(user, rawPassword);

        Optional<UserCredential> persistedCredential =
                userCredentialRepository.findByUser_Id(user.getId());

        assertThat(persistedCredential).isPresent();
        assertThat(credential.getId()).isEqualTo(user.getId());
        assertThat(persistedCredential.orElseThrow().getUser().getId())
                .isEqualTo(user.getId());
    }
    @Test
    @DisplayName("Should store password hash instead of raw password")
    void test_02() {
        User user = createUser();
        String rawPassword = "StrongPassword123!";

        UserCredential credential =
                userCredentialService.createCredential(user, rawPassword);

        UserCredential persistedCredential = userCredentialRepository
                .findByUser_Id(user.getId())
                .orElseThrow();

        assertThat(persistedCredential.getPasswordHash())
                .isNotEqualTo(rawPassword);

        assertThat(passwordService.matches(
                rawPassword,
                persistedCredential.getPasswordHash()
        )).isTrue();

        assertThat(credential.getPasswordHash())
                .isEqualTo(persistedCredential.getPasswordHash());
    }
    @Test
    @DisplayName("Should associate credential with the correct user")
    void test_03() {
        User user1 = createUser();
        User user2 = createUser();

        UserCredential credential =
                userCredentialService.createCredential(
                        user1,
                        "StrongPassword123!"
                );

        assertThat(credential.getUser().getId())
                .isEqualTo(user1.getId());

        assertThat(credential.getId())
                .isEqualTo(user1.getId());

        assertThat(userCredentialRepository.findByUser_Id(user1.getId()))
                .isPresent();

        assertThat(userCredentialRepository.findByUser_Id(user2.getId()))
                .isEmpty();
    }
    @Test
    @DisplayName("Should reject null user")
    void test_04() {
        long credentialsBefore = userCredentialRepository.count();

        assertThatThrownBy(() ->
                userCredentialService.createCredential(
                        null,
                        "StrongPassword123!"
                ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("User is required");

        assertThat(userCredentialRepository.count())
                .isEqualTo(credentialsBefore);
    }
    @Test
    @DisplayName("Should reject null password")
    void test_05() {
        User user = createUser();

        assertThatThrownBy(() ->
                userCredentialService.createCredential(user, null))
                .isInstanceOf(PasswordValidationException.class);

        assertThat(userCredentialRepository.findByUser_Id(user.getId()))
                .isEmpty();
    }
    @Test
    @DisplayName("Should reject empty password")
    void test_06() {
        User user = createUser();

        assertThatThrownBy(() ->
                userCredentialService.createCredential(user, ""))
                .isInstanceOf(PasswordValidationException.class);

        assertThat(userCredentialRepository.findByUser_Id(user.getId()))
                .isEmpty();
    }
    @Test
    @DisplayName("Should reject password outside allowed length")
    void test_07() {
        User user = createUser();

        String tooShortPassword = "A".repeat(14);
        String tooLongPassword = "A".repeat(129);

        assertThatThrownBy(() ->
                userCredentialService.createCredential(
                        user,
                        tooShortPassword
                ))
                .isInstanceOf(PasswordValidationException.class);

        assertThatThrownBy(() ->
                userCredentialService.createCredential(
                        user,
                        tooLongPassword
                ))
                .isInstanceOf(PasswordValidationException.class);

        assertThat(userCredentialRepository.findByUser_Id(user.getId()))
                .isEmpty();
    }
    @Test
    @DisplayName("Should generate different hashes for the same password")
    void test_08() {
        User user1 = createUser();
        User user2 = createUser();

        String rawPassword = "StrongPassword123!";

        UserCredential credential1 =
                userCredentialService.createCredential(user1, rawPassword);

        UserCredential credential2 =
                userCredentialService.createCredential(user2, rawPassword);

        assertThat(credential1.getPasswordHash())
                .isNotEqualTo(credential2.getPasswordHash());

        assertThat(passwordService.matches(
                rawPassword,
                credential1.getPasswordHash()
        )).isTrue();

        assertThat(passwordService.matches(
                rawPassword,
                credential2.getPasswordHash()
        )).isTrue();
    }
    @Test
    @DisplayName("Should initialize credential timestamps")
    void test_09() {
        User user = createUser();

        Instant beforeCreation = Instant.now();

        userCredentialService.createCredential(
                user,
                "StrongPassword123!"
        );

        Instant afterCreation = Instant.now();

        UserCredential persistedCredential = userCredentialRepository
                .findByUser_Id(user.getId())
                .orElseThrow();

        assertThat(persistedCredential.getPasswordChangedAt())
                .isBetween(beforeCreation, afterCreation);

        assertThat(persistedCredential.getCreatedAt())
                .isBetween(beforeCreation, afterCreation);

        assertThat(persistedCredential.getUpdatedAt())
                .isBetween(beforeCreation, afterCreation);
    }
    @Test
    @DisplayName("Should prevent multiple credentials for the same user")
    void test_10() {
        User user = createUser();

        userCredentialService.createCredential(
                user,
                "StrongPassword123!"
        );

        assertThatThrownBy(() ->
                userCredentialService.createCredential(
                        user,
                        "AnotherStrongPassword123!"
                ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User already has a credential");

        assertThat(userCredentialRepository.findByUser_Id(user.getId()))
                .isPresent();
    }
}
