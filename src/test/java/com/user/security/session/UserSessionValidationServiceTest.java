package com.user.security.session;

import com.user.identity.entity.UserSession;
import com.user.identity.repository.UserSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserSessionValidationServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID SESSION_ID = UUID.randomUUID();

    private static final Instant NOW =
            Instant.parse("2026-12-01T22:00:00Z");

    private UserSessionRepository userSessionRepository;
    private UserSessionValidationService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        userSessionRepository = mock(UserSessionRepository.class);

        clock = Clock.fixed(NOW, ZoneOffset.UTC);

        service = new UserSessionValidationService(
                userSessionRepository,
                clock
        );
    }

    @Test
    @DisplayName("Should return true when session is active")
    void test_01() {
        UserSession session = mock(UserSession.class);

        when(session.getRevokedAt()).thenReturn(null);
        when(session.getExpiresAt()).thenReturn(NOW.plusSeconds(60));

        when(userSessionRepository.findByIdAndUser_Id(
                SESSION_ID,
                USER_ID
        )).thenReturn(Optional.of(session));

        assertThat(service.isActive(USER_ID, SESSION_ID)).isTrue();
    }

    @Test
    @DisplayName("Should return false when session does not exist")
    void test_02() {
        when(userSessionRepository.findByIdAndUser_Id(
                SESSION_ID,
                USER_ID
        )).thenReturn(Optional.empty());

        assertThat(service.isActive(USER_ID, SESSION_ID)).isFalse();
    }

    @Test
    @DisplayName("Should return false when session is revoked")
    void test_03() {
        UserSession session = mock(UserSession.class);

        when(session.getRevokedAt()).thenReturn(NOW.minusSeconds(10));

        when(userSessionRepository.findByIdAndUser_Id(
                SESSION_ID,
                USER_ID
        )).thenReturn(Optional.of(session));

        assertThat(service.isActive(USER_ID, SESSION_ID)).isFalse();
    }

    @Test
    @DisplayName("Should return false when session is expired")
    void test_04() {
        UserSession session = mock(UserSession.class);

        when(session.getRevokedAt()).thenReturn(null);
        when(session.getExpiresAt()).thenReturn(NOW);

        when(userSessionRepository.findByIdAndUser_Id(
                SESSION_ID,
                USER_ID
        )).thenReturn(Optional.of(session));

        assertThat(service.isActive(USER_ID, SESSION_ID)).isFalse();
    }

    @Test
    @DisplayName("Should reject null user ID")
    void test_05() {
        assertThatNullPointerException()
                .isThrownBy(() -> service.isActive(null, SESSION_ID));
    }

    @Test
    @DisplayName("Should reject null session ID")
    void test_06() {
        assertThatNullPointerException()
                .isThrownBy(() -> service.isActive(USER_ID, null));
    }
}
