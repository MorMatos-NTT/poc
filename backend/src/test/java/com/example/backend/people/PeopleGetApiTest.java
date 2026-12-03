package com.example.backend.people;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.web.servlet.MvcResult;

/** US-006/AC-09 and US-008 read side: {@code GET /people/{id}} (operation getPerson). */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class PeopleGetApiTest extends PeopleApiTestSupport {

    @Test
    @Tag("US-006/AC-09")
    void shouldOpenAListedPersonWithTheSameRepresentationAsTheListItem() throws Exception {
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        MvcResult listed = list(REGISTERED).andExpect(status().isOk()).andReturn();
        tools.jackson.databind.JsonNode items = new tools.jackson.databind.json.JsonMapper()
            .readTree(listed.getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(items).hasSize(2);

        for (tools.jackson.databind.JsonNode item : items) {
            read(REGISTERED, item.get("id").asString())
                .andExpect(status().isOk())
                .andExpect(content().json(item.toString(), true));
        }
    }

    @Test
    @Tag("US-008/AC-01")
    void shouldReturnThePersonWithNullDateOfDeathWhenUnknownForRegistered() throws Exception {
        long id = createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        read(REGISTERED, String.valueOf(id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", aMapWithSize(5)))
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.name").value("Grace"))
            .andExpect(jsonPath("$.surname").value("Murray"))
            .andExpect(jsonPath("$.dateOfBirth").value("1980-05-17"))
            .andExpect(jsonPath("$.dateOfDeath").value(org.hamcrest.Matchers.is((Object) null)));
    }

    @Test
    @Tag("US-008/AC-01")
    void shouldReturnDateOfDeathAsIsoDateWhenKnownForRegistered() throws Exception {
        long id = createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));

        read(REGISTERED, String.valueOf(id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dateOfDeath").value("1852-11-27"));
    }

    @Test
    @Tag("US-008/AC-02")
    void shouldReturnTheSameContentForAdminWithoutRegisteredRole() throws Exception {
        long id = createAsAdmin(validPerson());

        String asRegistered =
            read(REGISTERED, String.valueOf(id)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String asAdmin =
            read(ADMIN, String.valueOf(id)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(asAdmin).isEqualTo(asRegistered);
    }

    @Test
    @Tag("US-008/AC-03")
    void shouldReturn404PersonNotFoundForUnknownId() throws Exception {
        createAsAdmin(validPerson());

        read(REGISTERED, "987654321")
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        read(REGISTERED, "-1").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));
        read(REGISTERED, "9223372036854775807")
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));
    }

    @Test
    @Tag("US-008/AC-04")
    void shouldReturn401UnauthenticatedOnGetWithoutSession() throws Exception {
        long id = createAsAdmin(validPerson());

        read(null, String.valueOf(id))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @Tag("US-008/AC-05")
    void shouldReturn403ForbiddenOnGetWithoutAnAllowedRole() throws Exception {
        long id = createAsAdmin(validPerson());

        read(OTHER_ROLE, String.valueOf(id)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        read(NO_ROLE, String.valueOf(id)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808", "-9223372036854775809", "0x10", "+1", "1e3", "1,2"})
    @Tag("US-008/AC-19")
    void shouldReturn400MalformedRequestOnGetWhenIdIsNotAnInt64(String id) throws Exception {
        createAsAdmin(validPerson());

        read(REGISTERED, id)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        read(ADMIN, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldCheckAuthenticationAndAuthorizationBeforeThePathId() throws Exception {
        read(null, "abc").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        read(OTHER_ROLE, "abc").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
