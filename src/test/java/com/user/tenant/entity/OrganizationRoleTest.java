package com.user.tenant.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class OrganizationRoleTest {

    private Organization createOrganization() {
        return new Organization("Organization Test", "organization-test");
    }

    @Test
    @DisplayName("Should create organization role with valid data")
    void test_01() {
        Organization organization = createOrganization();

        OrganizationRole role = new OrganizationRole(
                organization,
                "ADMIN",
                "Administrator",
                "Organization administrator"
        );

        assertNotNull(role);
        assertEquals(organization, role.getOrganization());
        assertEquals("ADMIN", role.getCode());
        assertEquals("Administrator", role.getName());
        assertEquals("Organization administrator", role.getDescription());
    }

    @Test
    @DisplayName("Should reject null organization")
    void test_02() {
        assertThrows(NullPointerException.class, () ->
                new OrganizationRole(
                        null,
                        "ADMIN",
                        "Administrator",
                        "Description"
                )
        );
    }

    @Test
    @DisplayName("Should reject invalid role code")
    void test_03() {
        Organization organization = createOrganization();

        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, null, "Admin", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "", "Admin", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "   ", "Admin", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "A".repeat(61), "Admin", null)
                )
        );
    }

    @Test
    @DisplayName("Should reject invalid role name")
    void test_04() {
        Organization organization = createOrganization();

        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "ADMIN", null, null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "ADMIN", "", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "ADMIN", "   ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new OrganizationRole(organization, "ADMIN", "A".repeat(101), null)
                )
        );
    }

    @Test
    @DisplayName("Should reject description longer than 255 characters")
    void test_05() {
        Organization organization = createOrganization();

        assertThrows(IllegalArgumentException.class, () ->
                new OrganizationRole(
                        organization,
                        "ADMIN",
                        "Administrator",
                        "A".repeat(256)
                )
        );
    }

    @Test
    @DisplayName("Should update role name")
    void test_06() {
        OrganizationRole role = new OrganizationRole(
                createOrganization(),
                "ADMIN",
                "Administrator",
                null
        );

        role.updateName("Organization Administrator");

        assertEquals("Organization Administrator", role.getName());
    }

    @Test
    @DisplayName("Should update role description")
    void test_07() {
        OrganizationRole role = new OrganizationRole(
                createOrganization(),
                "ADMIN",
                "Administrator",
                "Old description"
        );

        role.updateDescription("New description");

        assertEquals("New description", role.getDescription());
    }

    @Test
    @DisplayName("Should initialize systemRole as false")
    void test_08() {
        OrganizationRole role = new OrganizationRole(
                createOrganization(),
                "ADMIN",
                "Administrator",
                null
        );

        assertFalse(role.isSystemRole());
    }

    @Test
    @DisplayName("Should set createdAt and updatedAt when persisted")
    void test_09() {
        Instant fixedInstant = Instant.parse("2026-01-01T10:00:00Z");

        Clock fixedClock = Clock.fixed(
                fixedInstant,
                ZoneOffset.UTC
        );

        OrganizationRole role = new OrganizationRole(
                createOrganization(),
                "ADMIN",
                "Administrator",
                null,
                fixedClock
        );

        role.onCreate();

        assertEquals(fixedInstant, role.getCreatedAt());
        assertEquals(fixedInstant, role.getUpdatedAt());
    }
    @Test
    @DisplayName("Should update updatedAt when entity is updated")
    void test_10() {
        Instant creationInstant = Instant.parse("2026-01-01T10:00:00Z");
        Instant updateInstant = Instant.parse("2026-01-01T11:00:00Z");

        MutableClock clock = new MutableClock(creationInstant);

        OrganizationRole role = new OrganizationRole(
                createOrganization(),
                "ADMIN",
                "Administrator",
                null,
                clock
        );

        role.onCreate();

        assertEquals(creationInstant, role.getUpdatedAt());

        clock.advanceTo(updateInstant);

        role.updateName("New Administrator");
        role.onUpdate();

        assertEquals(updateInstant, role.getUpdatedAt());
    }

    private static class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        public void advanceTo(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
