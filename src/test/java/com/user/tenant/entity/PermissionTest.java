package com.user.tenant.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class PermissionTest {

    @Test
    @DisplayName("Should create permission with valid data")
    void test_01() {
        Permission permission = new Permission(
                "USER_READ",
                "USER",
                "READ",
                "Allows reading users"
        );

        assertNotNull(permission);
        assertEquals("USER_READ", permission.getCode());
        assertEquals("USER", permission.getResource());
        assertEquals("READ", permission.getAction());
        assertEquals("Allows reading users", permission.getDescription());
    }
    @Test
    @DisplayName("Should reject invalid permission code")
    void test_02() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission(null, "USER", "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("", "USER", "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("   ", "USER", "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("A".repeat(121), "USER", "READ", null)
                )
        );
    }
    @Test
    @DisplayName("Should reject invalid permission resource")
    void test_03() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", null, "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "", "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "   ", "READ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "A".repeat(81), "READ", null)
                )
        );
    }
    @Test
    @DisplayName("Should reject invalid permission action")
    void test_04() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "USER", null, null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "USER", "", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "USER", "   ", null)
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new Permission("USER_READ", "USER", "A".repeat(41), null)
                )
        );
    }
    @Test
    @DisplayName("Should reject description longer than 255 characters")
    void test_05() {
        assertThrows(IllegalArgumentException.class, () ->
                new Permission(
                        "USER_READ",
                        "USER",
                        "READ",
                        "A".repeat(256)
                )
        );
    }
    @Test
    @DisplayName("Should allow null description")
    void test_06() {
        Permission permission = new Permission(
                "USER_READ",
                "USER",
                "READ",
                null
        );

        assertNull(permission.getDescription());
    }
    @Test
    @DisplayName("Should trim permission fields")
    void test_07() {
        Permission permission = new Permission(
                " USER_READ ",
                " USER ",
                " READ ",
                "Description"
        );

        assertEquals("USER_READ", permission.getCode());
        assertEquals("USER", permission.getResource());
        assertEquals("READ", permission.getAction());
    }
    @Test
    @DisplayName("Should initialize createdAt when persisted")
    void test_08() {
        Instant fixedInstant = Instant.parse("2026-01-01T10:00:00Z");

        Clock fixedClock = Clock.fixed(
                fixedInstant,
                ZoneOffset.UTC
        );

        Permission permission = new Permission(
                "USER_READ",
                "USER",
                "READ",
                null,
                fixedClock
        );

        permission.onCreate();

        assertEquals(fixedInstant, permission.getCreatedAt());
    }
    @Test
    @DisplayName("Should reject null Clock")
    void test_09() {
        assertThrows(NullPointerException.class, () ->
                new Permission(
                        "USER_READ",
                        "USER",
                        "READ",
                        null,
                        null
                )
        );
    }
    @Test
    @DisplayName("Should not expose methods to modify permission fields")
    void test_10() {
        assertAll(
                () -> assertThrows(NoSuchMethodException.class, () ->
                        Permission.class.getDeclaredMethod(
                                "updateCode", String.class
                        )
                ),
                () -> assertThrows(NoSuchMethodException.class, () ->
                        Permission.class.getDeclaredMethod(
                                "updateResource", String.class
                        )
                ),
                () -> assertThrows(NoSuchMethodException.class, () ->
                        Permission.class.getDeclaredMethod(
                                "updateAction", String.class
                        )
                )
        );
    }
}
