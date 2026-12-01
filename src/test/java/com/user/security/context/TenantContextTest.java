package com.user.security.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantContextTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Should store organization ID")
    void test_01() {
        UUID organizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(organizationId);

        assertThat(TenantContext.getOrganizationId())
                .isEqualTo(organizationId);
    }

    @Test
    @DisplayName("Should retrieve stored organization ID")
    void test_02() {
        UUID organizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(organizationId);

        UUID result = TenantContext.getOrganizationId();

        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(organizationId);
    }

    @Test
    @DisplayName("Should return null when no organization ID is stored")
    void test_03() {
        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }

    @Test
    @DisplayName("Should reject null organization ID")
    void test_04() {
        assertThatThrownBy(() ->
                TenantContext.setOrganizationId(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Organization ID is required");

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }

    @Test
    @DisplayName("Should clear stored organization ID")
    void test_05() {
        UUID organizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(organizationId);

        TenantContext.clear();

        assertThat(TenantContext.getOrganizationId())
                .isNull();
    }

    @Test
    @DisplayName("Should isolate organization context between threads")
    void test_06() throws InterruptedException {
        UUID mainOrganizationId = UUID.randomUUID();
        UUID workerOrganizationId = UUID.randomUUID();

        AtomicReference<UUID> workerInitialContext =
                new AtomicReference<>();

        AtomicReference<UUID> workerStoredContext =
                new AtomicReference<>();

        AtomicReference<UUID> workerContextAfterClear =
                new AtomicReference<>();

        TenantContext.setOrganizationId(mainOrganizationId);

        Thread worker = new Thread(() -> {
            workerInitialContext.set(
                    TenantContext.getOrganizationId()
            );

            TenantContext.setOrganizationId(workerOrganizationId);

            workerStoredContext.set(
                    TenantContext.getOrganizationId()
            );

            TenantContext.clear();

            workerContextAfterClear.set(
                    TenantContext.getOrganizationId()
            );
        });

        worker.start();
        worker.join();

        assertThat(workerInitialContext.get())
                .isNull();

        assertThat(workerStoredContext.get())
                .isEqualTo(workerOrganizationId);

        assertThat(workerContextAfterClear.get())
                .isNull();

        assertThat(TenantContext.getOrganizationId())
                .isEqualTo(mainOrganizationId);
    }
}
