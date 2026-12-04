package com.user.identity.service;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

@TestConfiguration
public class PasswordRecoveryTestClockConfig {

    private static final AtomicReference<Instant> CURRENT_TIME =
            new AtomicReference<>(Instant.parse("2026-12-01T20:00:00Z"));

    @Bean
    @Primary
    Clock passwordRecoveryTestClock() {
        return new Clock() {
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
                return CURRENT_TIME.get();
            }
        };
    }

    public static void advanceSeconds(long seconds) {
        CURRENT_TIME.updateAndGet(instant -> instant.plusSeconds(seconds));
    }

    public static void reset() {
        CURRENT_TIME.set(Instant.parse("2026-12-01T20:00:00Z"));
    }
}
