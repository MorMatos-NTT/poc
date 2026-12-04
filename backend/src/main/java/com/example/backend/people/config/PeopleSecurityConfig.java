package com.example.backend.people.config;

import com.example.contracts.people.Error;
import com.example.contracts.people.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * ADR-0002: authorization on the roles {@code Registered} and {@code OSMDbAdmin} taken from the Spring Security
 * context; no login flow, no implicit role inheritance. The chain covers only {@code /people}; other paths are not
 * touched by this module. CSRF is disabled for this chain (no cookie login exists in the POC; see the open question
 * in US-008).
 *
 * <p>Profile {@code local} (manual testing only): HTTP Basic is enabled and two dummy users exist
 * (see {@link LocalUsersConfig}). Without that profile there is no way to authenticate, as ADR-0002 states.
 */
@Configuration(proxyBeanMethods = false)
class PeopleSecurityConfig {

    static final String REGISTERED = "Registered";
    static final String ADMIN = "OSMDbAdmin";

    @Bean
    SecurityFilterChain peopleSecurityFilterChain(HttpSecurity http, JsonMapper mapper, Environment environment)
            throws Exception {
        boolean basic = environment.acceptsProfiles(Profiles.of(LocalUsersConfig.PROFILE));
        AuthenticationEntryPoint unauthenticated = (request, response, e) -> {
            if (basic) {
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"people\"");
            }
            writeError(mapper, response, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED);
        };
        http.securityMatcher("/people", "/people/**")
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/people", "/people/*").hasAnyRole(REGISTERED, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/people").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/people/*").hasRole(ADMIN)
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler((request, response, e) ->
                                writeError(mapper, response, HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN)));
        if (basic) {
            // Wrong credentials are rejected by the Basic filter itself: reuse the contract's 401 body.
            http.httpBasic(b -> b.authenticationEntryPoint(unauthenticated));
        } else {
            http.httpBasic(AbstractHttpConfigurer::disable);
        }
        return http.build();
    }

    /** No users exist: keeps Boot from generating a default user and password (there is no login in the POC). */
    @Bean
    @Profile("!" + LocalUsersConfig.PROFILE)
    UserDetailsService noUsers() {
        return new InMemoryUserDetailsManager();
    }

    private static void writeError(JsonMapper mapper, HttpServletResponse response, HttpStatus status, ErrorCode code)
            throws java.io.IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(mapper.writeValueAsString(new Error(code)));
    }
}
