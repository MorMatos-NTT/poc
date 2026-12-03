package com.example.backend.people;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Fixed clock for the people tests: 2026-12-03T23:30:00Z. The clock zone is deliberately not UTC
 * (Pacific/Auckland, where it is already 2026-12-04) to prove that "today" is the UTC server date (assumption A-1).
 */
@TestConfiguration(proxyBeanMethods = false)
class FixedClockConfig {

    static final String TODAY_UTC = "2026-12-03";

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-12-03T23:30:00Z"), ZoneId.of("Pacific/Auckland"));
    }
}
