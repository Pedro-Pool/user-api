package com.user.identity.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserSessionLockIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    private TransactionTemplate transactionTemplate;
    private ExecutorService executor;

    private UserSession session;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        executor = Executors.newFixedThreadPool(2);

        transactionTemplate.executeWithoutResult(status -> {
            User user = new User(
                    "Test User",
                    "Test",
                    "User"
            );

            entityManager.persist(user);
            entityManager.flush();

            session = new UserSession(
                    user,
                    "Test Device",
                    "127.0.0.1",
                    "Integration Test",
                    Instant.now().plusSeconds(30L * 24 * 60 * 60)
            );

            entityManager.persist(session);
            entityManager.flush();
        });
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    @DisplayName("Should find session with pessimistic write lock")
    void test_01() {
        Optional<UserSession> result =
                transactionTemplate.execute(status ->
                        userSessionRepository.findByIdForUpdate(
                                session.getId()
                        )
                );

        assertTrue(result.isPresent());
        assertEquals(session.getId(), result.get().getId());
    }

    @Test
    @DisplayName("Should return empty when session does not exist")
    void test_02() {
        Optional<UserSession> result =
                transactionTemplate.execute(status ->
                        userSessionRepository.findByIdForUpdate(
                                java.util.UUID.randomUUID()
                        )
                );

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should make concurrent transaction wait for the lock")
    void test_03() throws Exception {
        CountDownLatch firstLocked = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        CountDownLatch secondAcquired = new CountDownLatch(1);

        Future<?> first = executor.submit(() ->
                transactionTemplate.executeWithoutResult(status -> {
                    userSessionRepository.findByIdForUpdate(
                            session.getId()
                    ).orElseThrow();

                    firstLocked.countDown();
                    await(releaseFirst);
                })
        );

        try {
            assertTrue(firstLocked.await(5, TimeUnit.SECONDS));

            Future<?> second = executor.submit(() -> {
                secondStarted.countDown();

                transactionTemplate.executeWithoutResult(status -> {
                    userSessionRepository.findByIdForUpdate(
                            session.getId()
                    ).orElseThrow();

                    secondAcquired.countDown();
                });
            });

            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));

            assertFalse(
                    secondAcquired.await(500, TimeUnit.MILLISECONDS),
                    "Second transaction should wait for the first lock"
            );

            releaseFirst.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(0, secondAcquired.getCount());

        } finally {
            releaseFirst.countDown();
        }
    }

    @Test
    @DisplayName("Should release lock after transaction commit")
    void test_04() throws Exception {
        verifyLockReleased(false);
    }

    @Test
    @DisplayName("Should release lock after transaction rollback")
    void test_05() throws Exception {
        verifyLockReleased(true);
    }

    private void verifyLockReleased(boolean rollback) throws Exception {
        CountDownLatch firstLocked = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondAcquired = new CountDownLatch(1);

        Future<?> first = executor.submit(() ->
                transactionTemplate.executeWithoutResult(status -> {
                    userSessionRepository.findByIdForUpdate(
                            session.getId()
                    ).orElseThrow();

                    firstLocked.countDown();
                    await(releaseFirst);

                    if (rollback) {
                        status.setRollbackOnly();
                    }
                })
        );

        try {
            assertTrue(firstLocked.await(5, TimeUnit.SECONDS));

            Future<?> second = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {
                        userSessionRepository.findByIdForUpdate(
                                session.getId()
                        ).orElseThrow();

                        secondAcquired.countDown();
                    })
            );

            assertFalse(
                    secondAcquired.await(500, TimeUnit.MILLISECONDS),
                    "Second transaction should wait for the lock"
            );

            releaseFirst.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(0, secondAcquired.getCount());

        } finally {
            releaseFirst.countDown();
        }
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for latch"
                );
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Thread interrupted while waiting",
                    exception
            );
        }
    }
}
