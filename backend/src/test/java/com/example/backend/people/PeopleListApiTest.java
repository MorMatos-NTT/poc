package com.example.backend.people;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

/** US-006: {@code GET /people} (operation listPeople), exercised through the HTTP API with simulated roles. */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class PeopleListApiTest extends PeopleApiTestSupport {

    @Test
    @Tag("US-006/AC-01")
    void shouldListEveryPersonWithExactlyTheContractFieldsForRegistered() throws Exception {
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        list(REGISTERED)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[0]", aMapWithSize(5)))
            .andExpect(jsonPath("$[0]", hasKey("id")))
            .andExpect(jsonPath("$[0]", hasKey("name")))
            .andExpect(jsonPath("$[0]", hasKey("surname")))
            .andExpect(jsonPath("$[0]", hasKey("dateOfBirth")))
            .andExpect(jsonPath("$[0]", hasKey("dateOfDeath")))
            .andExpect(jsonPath("$[0].name").value("Ada"))
            .andExpect(jsonPath("$[0].surname").value("Lovelace"))
            .andExpect(jsonPath("$[0].dateOfBirth").value("1815-12-10"))
            .andExpect(jsonPath("$[1].name").value("Grace"));
    }

    @Test
    @Tag("US-006/AC-01")
    void shouldIgnoreQueryParametersBecauseTheListHasNoPaginationFilterOrSearch() throws Exception {
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", null));
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/people").param("page", "0").param("size", "1").param("surname", "Murray").with(REGISTERED))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldOrderBySurnameThenNameThenIdByCodePointCaseSensitive() throws Exception {
        // Explicit ids: ids 9, 10 and 100 prove numeric (not textual) id ordering.
        insert(1, "A", "adams");
        insert(2, "A", "Zed");
        insert(3, "A", "Adams");
        insert(4, "b", "Same");
        insert(5, "B", "Same");
        insert(100, "Twin", "Pair");
        insert(10, "Twin", "Pair");
        insert(9, "Twin", "Pair");
        // U+FF5E (one UTF-16 unit) sorts before U+1F600 (a surrogate pair) by code point, the reverse of String.compareTo.
        insert(20, "A", "\uD83D\uDE00");
        insert(21, "A", "\uFF5E");

        list(REGISTERED)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(contains(3, 9, 10, 100, 5, 4, 2, 1, 21, 20)));
    }

    @Test
    @Tag("US-006/AC-03")
    void shouldReturnEmptyArrayWhenNoPeopleExist() throws Exception {
        list(REGISTERED).andExpect(status().isOk()).andExpect(content().json("[]", true));
    }

    @Test
    @Tag("US-006/AC-04")
    void shouldReturnDateOfDeathAsIsoDateWhenKnown() throws Exception {
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));

        list(REGISTERED).andExpect(status().isOk()).andExpect(jsonPath("$[0].dateOfDeath").value("1852-11-27"));
    }

    @Test
    @Tag("US-006/AC-05")
    void shouldReturnDateOfDeathPresentAsNullWhenUnknown() throws Exception {
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        list(REGISTERED)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0]", hasKey("dateOfDeath")))
            .andExpect(jsonPath("$[0].dateOfDeath").value(is((Object) null)));
    }

    @Test
    @Tag("US-006/AC-06")
    void shouldReturnTheSameListForAdminWithoutRegisteredRole() throws Exception {
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));

        String asRegistered = list(REGISTERED).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String asAdmin = list(ADMIN).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(asAdmin).isEqualTo(asRegistered);
    }

    @Test
    @Tag("US-006/AC-07")
    void shouldReturn401UnauthenticatedWithoutSession() throws Exception {
        list(null)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    @Tag("US-006/AC-08")
    void shouldReturn403ForbiddenWithoutAnAllowedRole() throws Exception {
        list(OTHER_ROLE).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        list(NO_ROLE).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private void insert(long id, String name, String surname) {
        jdbc.update("INSERT INTO person (id, name, surname, date_of_birth) VALUES (?, ?, ?, DATE '1980-01-01')",
            id, name, surname);
    }
}
