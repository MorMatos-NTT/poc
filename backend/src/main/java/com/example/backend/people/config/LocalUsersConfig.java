package com.example.backend.people.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Dummy users for manual testing of the API with HTTP Basic. Active only with the {@code local} profile
 * ({@code -Dspring-boot.run.profiles=local}); never enable it outside a developer machine. The passwords are
 * public on purpose and stored as plain text ({@code {noop}}).
 *
 * <p>Roles are not inherited: {@code admin} has only {@code OSMDbAdmin} and {@code registered} only {@code Registered}
 * (ADR-0002).
 */
@Configuration(proxyBeanMethods = false)
@Profile(LocalUsersConfig.PROFILE)
class LocalUsersConfig {

    static final String PROFILE = "local";

    @Bean
    UserDetailsService localUsers() {
        return new InMemoryUserDetailsManager(
                User.withUsername("admin").password("{noop}admin123").roles(PeopleSecurityConfig.ADMIN).build(),
                User.withUsername("registered").password("{noop}registered123").roles(PeopleSecurityConfig.REGISTERED).build());
    }
}
