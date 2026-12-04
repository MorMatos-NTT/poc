package com.example.backend.people;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Fixed "today": 2026-12-04 (UTC), so date rules are deterministic (A-1). */
@TestConfiguration(proxyBeanMethods = false)
class FixedClockTestConfig {

    static final String TODAY = "2026-12-04";
    static final String YESTERDAY = "2026-12-03";
    static final String TOMORROW = "2026-12-05";

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(Instant.parse(TODAY + "T23:59:59Z"), ZoneOffset.UTC);
    }
}
