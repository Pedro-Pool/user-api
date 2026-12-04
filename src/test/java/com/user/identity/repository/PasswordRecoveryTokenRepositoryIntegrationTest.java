package com.user.identity.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.PasswordRecoveryToken;
import com.user.identity.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class PasswordRecoveryTokenRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private PasswordRecoveryTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    private static final Instant NOW =
            Instant.parse("2026-12-01T12:00:00Z");

    @Test
    @DisplayName("Should persist and retrieve password recovery token")
    void test_01() {
        User user = createUser();
        byte[] hash = createHash(1);

        PasswordRecoveryToken token = createToken(user, hash);
        token = tokenRepository.saveAndFlush(token);

        PasswordRecoveryToken persisted =
                tokenRepository.findById(token.getId()).orElseThrow();

        assertThat(persisted.getId()).isEqualTo(token.getId());
        assertThat(persisted.getUser().getId()).isEqualTo(user.getId());
        assertThat(persisted.getTokenHash()).containsExactly(hash);
        assertThat(persisted.getCreatedAt()).isNotNull();
        assertThat(persisted.getExpiresAt()).isEqualTo(token.getExpiresAt());
    }

    @Test
    @DisplayName("Should find active token by hash")
    void test_02() {
        User user = createUser();
        byte[] hash = createHash(2);

        tokenRepository.saveAndFlush(createToken(user, hash));

        var result = tokenRepository
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(hash);

        assertThat(result).isPresent();
        assertThat(result.get().getTokenHash()).containsExactly(hash);
    }

    @Test
    @DisplayName("Should not find consumed token")
    void test_03() {
        User user = createUser();
        byte[] hash = createHash(3);

        PasswordRecoveryToken token =
                tokenRepository.saveAndFlush(createToken(user, hash));

        token.consume(NOW);
        tokenRepository.flush();

        assertThat(tokenRepository
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(hash))
                .isEmpty();
    }

    @Test
    @DisplayName("Should not find revoked token")
    void test_04() {
        User user = createUser();
        byte[] hash = createHash(4);

        PasswordRecoveryToken token =
                tokenRepository.saveAndFlush(createToken(user, hash));

        token.revoke(NOW);
        tokenRepository.flush();

        assertThat(tokenRepository
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(hash))
                .isEmpty();
    }

    @Test
    @DisplayName("Should find all tokens belonging to a user")
    void test_05() {
        User user = createUser();

        tokenRepository.saveAndFlush(createToken(user, createHash(5)));
        tokenRepository.saveAndFlush(createToken(user, createHash(6)));

        assertThat(tokenRepository.findAllByUser_Id(user.getId()))
                .hasSize(2);
    }

    @Test
    @DisplayName("Should find only active tokens belonging to a user")
    void test_06() {
        User user = createUser();

        PasswordRecoveryToken active =
                createToken(user, createHash(7));

        PasswordRecoveryToken consumed =
                createToken(user, createHash(8));

        PasswordRecoveryToken revoked =
                createToken(user, createHash(9));

        consumed.consume(NOW);
        revoked.revoke(NOW);

        tokenRepository.saveAndFlush(active);
        tokenRepository.saveAndFlush(consumed);
        tokenRepository.saveAndFlush(revoked);

        var result = tokenRepository
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId());

        assertThat(result)
                .hasSize(1)
                .extracting(PasswordRecoveryToken::getTokenHash)
                .containsExactly(active.getTokenHash());
    }

    @Test
    @DisplayName("Should isolate tokens belonging to different users")
    void test_07() {
        User firstUser = createUser();
        User secondUser = createUser();

        tokenRepository.saveAndFlush(
                createToken(firstUser, createHash(10)));

        tokenRepository.saveAndFlush(
                createToken(secondUser, createHash(11)));

        assertThat(tokenRepository.findAllByUser_Id(firstUser.getId()))
                .hasSize(1);

        assertThat(tokenRepository.findAllByUser_Id(secondUser.getId()))
                .hasSize(1);
    }

    @Test
    @DisplayName("Should prevent duplicate token hashes")
    void test_08() {
        User firstUser = createUser();
        User secondUser = createUser();

        byte[] hash = createHash(12);

        tokenRepository.saveAndFlush(
                createToken(firstUser, hash));

        assertThatThrownBy(() ->
                tokenRepository.saveAndFlush(
                        createToken(secondUser, hash)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User createUser() {
        User user = new User(
                "Test",
                "pedro",
                "silva"
        );

        return userRepository.saveAndFlush(user);
    }

    private PasswordRecoveryToken createToken(User user, byte[] hash) {
        return new PasswordRecoveryToken(
                user,
                hash,
                Instant.now().plusSeconds(900)
        );
    }

    private byte[] createHash(int seed) {
        byte[] hash = new byte[32];
        hash[0] = (byte) seed;
        return hash;
    }
}
