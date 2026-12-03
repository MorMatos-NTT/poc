package com.example.backend.people.internal;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PeopleConfig {

    /** Injectable clock; "today" for validation is its date in UTC (assumption A-1). */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
