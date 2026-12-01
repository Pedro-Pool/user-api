package com.user.security.token.refresh;

import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.UserSession;
import com.user.identity.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-11-26T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    private static final String RAW_TOKEN =
            "test-refresh-token";

    private static final byte[] TOKEN_HASH =
            new byte[32];

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private RefreshTokenGenerator refreshTokenGenerator;

    @Mock
    private RefreshTokenRotationTransaction rotationTransaction;

    @Mock
    private RefreshTokenReuseHandler reuseHandler;

    @Mock
    private UserSession session;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(
                refreshTokenRepository,
                refreshTokenGenerator,
                rotationTransaction,
                reuseHandler,
                CLOCK
        );
    }
    private void stubValidSession() {
        when(session.getId()).thenReturn(UUID.randomUUID());
        when(session.getRevokedAt()).thenReturn(null);
        when(session.getLastSeenAt()).thenReturn(NOW.minusSeconds(60));
        when(session.getExpiresAt()).thenReturn(
                NOW.plusSeconds(30L * 24 * 60 * 60)
        );
        when(session.getRefreshTokenFamilyId()).thenReturn(UUID.randomUUID());
    }

    private void stubGenerator() {
        when(refreshTokenGenerator.generate()).thenReturn(RAW_TOKEN);
        when(refreshTokenGenerator.hash(RAW_TOKEN)).thenReturn(
                TOKEN_HASH.clone()
        );
    }

    @Test
    @DisplayName("Should issue refresh token successfully")
    void test_01() {
        stubValidSession();
        stubGenerator();

        IssuedRefreshToken result = service.issue(session);

        assertNotNull(result);
        assertEquals(RAW_TOKEN, result.rawToken());

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Should persist only token hash")
    void test_02() {
        stubValidSession();
        stubGenerator();

        service.issue(session);

        ArgumentCaptor<RefreshToken> captor =
                ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository).save(captor.capture());

        RefreshToken savedToken = captor.getValue();

        assertArrayEquals(TOKEN_HASH, savedToken.getTokenHash());
        assertNotEquals(
                RAW_TOKEN,
                new String(savedToken.getTokenHash())
        );
    }

    @Test
    @DisplayName("Should expire refresh token after seven days")
    void test_03() {
        stubValidSession();
        stubGenerator();

        IssuedRefreshToken result = service.issue(session);

        assertEquals(
                NOW.plusSeconds(7L * 24 * 60 * 60),
                result.expiresAt()
        );
    }

    @Test
    @DisplayName("Should limit expiration to session expiration")
    void test_04() {
        stubValidSession();
        stubGenerator();

        Instant sessionExpiration = NOW.plusSeconds(3600);

        when(session.getExpiresAt()).thenReturn(sessionExpiration);

        IssuedRefreshToken result = service.issue(session);

        assertEquals(sessionExpiration, result.expiresAt());
    }

    @Test
    @DisplayName("Should reject null session")
    void test_05() {
        assertThrows(
                NullPointerException.class,
                () -> service.issue(null)
        );

        verifyNoInteractions(refreshTokenRepository);
        verifyNoInteractions(refreshTokenGenerator);
    }

    @Test
    @DisplayName("Should reject session without persisted ID")
    void test_06() {
        when(session.getId()).thenReturn(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.issue(session)
        );

        verifyNoInteractions(refreshTokenRepository);
        verifyNoInteractions(refreshTokenGenerator);
    }

    @Test
    @DisplayName("Should reject revoked session")
    void test_07() {
        when(session.getId()).thenReturn(UUID.randomUUID());
        when(session.getRevokedAt()).thenReturn(
                NOW.minusSeconds(60)
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.issue(session)
        );

        verifyNoInteractions(refreshTokenRepository);
        verifyNoInteractions(refreshTokenGenerator);
    }

    @Test
    @DisplayName("Should reject expired session")
    void test_08() {
        when(session.getId()).thenReturn(UUID.randomUUID());
        when(session.getRevokedAt()).thenReturn(null);
        when(session.getExpiresAt()).thenReturn(NOW);

        assertThrows(
                IllegalStateException.class,
                () -> service.issue(session)
        );

        verifyNoInteractions(refreshTokenRepository);
        verifyNoInteractions(refreshTokenGenerator);
    }

    @Test
    @DisplayName("Should reject inactive session")
    void test_09() {
        when(session.getId()).thenReturn(UUID.randomUUID());
        when(session.getRevokedAt()).thenReturn(null);
        when(session.getExpiresAt()).thenReturn(NOW.plusSeconds(3600));
        when(session.getLastSeenAt()).thenReturn(
                NOW.minusSeconds(7L * 24 * 60 * 60)
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.issue(session)
        );

        verifyNoInteractions(refreshTokenRepository);
        verifyNoInteractions(refreshTokenGenerator);
    }
    @Test
    @DisplayName("Should coordinate successful refresh token rotation")
    void test_10() {
        IssuedRefreshToken issuedToken = new IssuedRefreshToken(
                "new-refresh-token",
                NOW.plusSeconds(7L * 24 * 60 * 60)
        );

        RefreshTokenRotationResult expected =
                RefreshTokenRotationResult.success(issuedToken);

        when(rotationTransaction.rotate(RAW_TOKEN))
                .thenReturn(expected);

        RefreshTokenRotationResult result = service.rotate(RAW_TOKEN);

        assertNotNull(result);
        assertTrue(result.isSuccessful());
        assertSame(expected, result);

        verify(rotationTransaction).rotate(RAW_TOKEN);
        verifyNoInteractions(reuseHandler);
    }
    @Test
    @DisplayName("Should not revoke session for other rotation errors")
    void test_11() {
        RefreshTokenRotationResult expected =
                RefreshTokenRotationResult.failure(
                        RefreshTokenErrorCode.INVALID_TOKEN
                );

        when(rotationTransaction.rotate(RAW_TOKEN))
                .thenReturn(expected);

        RefreshTokenRotationResult result = service.rotate(RAW_TOKEN);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertEquals(
                RefreshTokenErrorCode.INVALID_TOKEN,
                result.errorCode()
        );
        assertFalse(result.sessionRevocationRequired());

        verify(rotationTransaction).rotate(RAW_TOKEN);
        verifyNoInteractions(reuseHandler);
    }
    @Test
    @DisplayName("Should revoke session when refresh token is reused")
    void test_12() {
        UUID sessionId = UUID.randomUUID();

        RefreshTokenRotationResult expected =
                RefreshTokenRotationResult.reused(sessionId);

        when(rotationTransaction.rotate(RAW_TOKEN))
                .thenReturn(expected);

        RefreshTokenRotationResult result = service.rotate(RAW_TOKEN);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertEquals(
                RefreshTokenErrorCode.REUSED_TOKEN,
                result.errorCode()
        );
        assertTrue(result.sessionRevocationRequired());
        assertEquals(sessionId, result.sessionId());

        verify(rotationTransaction).rotate(RAW_TOKEN);
        verify(reuseHandler).revokeSession(sessionId);
    }
}
