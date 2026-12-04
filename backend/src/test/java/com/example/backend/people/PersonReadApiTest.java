package com.example.backend.people;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** US-008: {@code GET /people/{id}} (reads, authorization, path id). */
class PersonReadApiTest extends PeopleApiTestSupport {

    @Test
    @Tag("US-008/AC-01")
    void shouldReturnPersonWithKnownDateOfDeathToRegistered() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        read(Long.toString(id), REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.surname").value("Lovelace"))
                .andExpect(jsonPath("$.dateOfBirth").value("1815-12-10"))
                .andExpect(jsonPath("$.dateOfDeath").value("1852-11-27"));
    }

    @Test
    @Tag("US-008/AC-01")
    void shouldReturnExplicitNullDateOfDeathWhenUnknown() throws Exception {
        long id = createAsAdmin("Grace", "Murray", "1980-05-17", null);

        read(Long.toString(id), REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateOfDeath").hasJsonPath())
                .andExpect(jsonPath("$.dateOfDeath").value(nullValue()));
    }

    @Test
    @Tag("US-008/AC-02")
    void shouldReturnTheSameContentToAdminWithoutRegisteredRole() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        String asRegistered = read(Long.toString(id), REGISTERED).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String asAdmin = read(Long.toString(id), ADMIN).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertEquals(asRegistered, asAdmin);
    }

    @Test
    @Tag("US-008/AC-03")
    void shouldReturn404WhenIdMatchesNoPerson() throws Exception {
        read("424242", REGISTERED)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));
    }

    @Test
    @Tag("US-008/AC-04")
    void shouldReturn401ForReadWithoutSession() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", null);

        read(Long.toString(id), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @Tag("US-008/AC-05")
    void shouldReturn403ForReadWithoutAnAllowedRole() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", null);

        read(Long.toString(id), NO_ROLE)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        read(Long.toString(id), OTHER_ROLE)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808", "-9223372036854775809", "1e3", "+1", "0x10"})
    @Tag("US-008/AC-19")
    void shouldReturn400MalformedForANonInt64IdOnRead(String id) throws Exception {
        read(id, REGISTERED).andExpect(malformed());
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldAcceptTheInt64BoundsAsIdsAndAnswer404() throws Exception {
        read("9223372036854775807", REGISTERED)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));
        read("-9223372036854775808", REGISTERED)
                .andExpect(status().isNotFound());
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldCheckAuthenticationAndAuthorizationBeforeThePathId() throws Exception {
        read("abc", null).andExpect(status().isUnauthorized());
        read("abc", NO_ROLE).andExpect(status().isForbidden());
    }
}
