package com.example.backend.people.web;

import com.example.contracts.people.Error;
import com.example.contracts.people.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Authorization of the {@code people} endpoints (ADR-0002): roles come from the Spring Security context; there is no
 * login flow, no implicit role inheritance and no CSRF protection in this POC slice.
 * No session gives {@code 401 UNAUTHENTICATED}; a session without an allowed role gives {@code 403 FORBIDDEN}.
 * Role names map to the authorities {@code ROLE_Registered} and {@code ROLE_OSMDbAdmin}.
 */
@Configuration(proxyBeanMethods = false)
class PeopleSecurityConfig {

    static final String REGISTERED = "Registered";
    static final String ADMIN = "OSMDbAdmin";

    @Bean
    SecurityFilterChain peopleSecurityFilterChain(HttpSecurity http, JsonMapper json) throws Exception {
        AuthenticationEntryPoint unauthenticated = (request, response, e) ->
            writeError(json, response, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED);
        AccessDeniedHandler forbidden = (request, response, e) ->
            writeError(json, response, HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN);
        http
            .securityMatcher("/people", "/people/**")
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/people", "/people/*").hasAnyRole(REGISTERED, ADMIN)
                .requestMatchers(HttpMethod.POST, "/people").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/people/*").hasRole(ADMIN)
                .anyRequest().hasAnyRole(REGISTERED, ADMIN))
            .csrf(AbstractHttpConfigurer::disable)
            .exceptionHandling(handling -> handling
                .authenticationEntryPoint(unauthenticated)
                .accessDeniedHandler(forbidden))
            .anonymous(Customizer.withDefaults());
        return http.build();
    }

    private static void writeError(JsonMapper json, HttpServletResponse response, HttpStatus status, ErrorCode code)
        throws java.io.IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(json.writeValueAsString(new Error(code)));
    }
}
