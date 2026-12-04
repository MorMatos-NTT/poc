package com.example.backend.people;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** US-006: {@code GET /people} and opening a person from the list. */
class PeopleListApiTest extends PeopleApiTestSupport {

    @Test
    @Tag("US-006/AC-01")
    void shouldListEveryPersonWithExactlyTheContractFields() throws Exception {
        long ada = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        long grace = createAsAdmin("Grace", "Murray", "1980-05-17", null);

        list(REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].*", hasSize(5)))
                .andExpect(jsonPath("$[0].id").value(ada))
                .andExpect(jsonPath("$[0].name").value("Ada"))
                .andExpect(jsonPath("$[0].surname").value("Lovelace"))
                .andExpect(jsonPath("$[0].dateOfBirth").value("1815-12-10"))
                .andExpect(jsonPath("$[0].dateOfDeath").value("1852-11-27"))
                .andExpect(jsonPath("$[1].*", hasSize(5)))
                .andExpect(jsonPath("$[1].id").value(grace));
    }

    @Test
    @Tag("US-006/AC-01")
    void shouldIgnorePaginationFilterAndSearchParameters() throws Exception {
        createAsAdmin("Ada", "Lovelace", "1815-12-10", null);
        createAsAdmin("Grace", "Murray", "1980-05-17", null);

        mvc.perform(get("/people").param("page", "1").param("size", "1").param("surname", "Murray").param("q", "x")
                        .with(REGISTERED))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldOrderBySurnameThenNameThenIdByCodePointCaseSensitive() throws Exception {
        long adams = createAsAdmin("Ann", "adams", "1990-01-01", null);
        long zedB = createAsAdmin("b", "Zed", "1990-01-01", null);
        long zedUpperB = createAsAdmin("B", "Zed", "1990-01-01", null);
        long zedA = createAsAdmin("A", "Zed", "1990-01-01", null);
        long accent = createAsAdmin("Emile", "\u00C9mile", "1990-01-01", null);
        long emoji = createAsAdmin("Smile", "\uD83D\uDE00", "1990-01-01", null);
        long fullwidth = createAsAdmin("Tilde", "\uFF5E", "1990-01-01", null);

        // 'Z' (U+005A) < 'a' (U+0061) < U+00C9 < U+FF5E < U+1F600 (code point order, not UTF-16 or locale order).
        list(REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains(
                        (int) zedA, (int) zedUpperB, (int) zedB, (int) adams, (int) accent, (int) fullwidth,
                        (int) emoji)));
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldBreakTiesByIdNumericallyNotAsText() throws Exception {
        long[] ids = new long[11];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = createAsAdmin("Same", "Same", "1990-01-01", null);
        }

        String response = list(REGISTERED).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var tree = json.readTree(response);
        for (int i = 0; i < ids.length; i++) {
            assertEquals(ids[i], tree.get(i).get("id").asLong(), "position " + i);
        }
    }

    @Test
    @Tag("US-006/AC-03")
    void shouldReturnEmptyArrayWhenNoPeopleExist() throws Exception {
        list(REGISTERED)
                .andExpect(status().isOk())
                .andExpect(content().string("[]"));
    }

    @Test
    @Tag("US-006/AC-04")
    void shouldReturnKnownDateOfDeathAsIsoDate() throws Exception {
        createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        list(REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dateOfDeath").value("1852-11-27"));
    }

    @Test
    @Tag("US-006/AC-05")
    void shouldReturnUnknownDateOfDeathAsExplicitNull() throws Exception {
        createAsAdmin("Grace", "Murray", "1980-05-17", null);

        list(REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dateOfDeath").hasJsonPath())
                .andExpect(jsonPath("$[0].dateOfDeath").value(nullValue()))
                .andExpect(jsonPath("$[0].*", hasSize(5)));
    }

    @Test
    @Tag("US-006/AC-06")
    void shouldReturnTheSameContentToAdminWithoutRegisteredRole() throws Exception {
        createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        createAsAdmin("Grace", "Murray", "1980-05-17", null);

        String asRegistered = list(REGISTERED).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String asAdmin = list(ADMIN).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(asRegistered, asAdmin);
    }

    @Test
    @Tag("US-006/AC-07")
    void shouldReturn401WithoutSession() throws Exception {
        list(null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @Tag("US-006/AC-08")
    void shouldReturn403WithoutAnAllowedRole() throws Exception {
        list(NO_ROLE)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        list(OTHER_ROLE)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @Tag("US-006/AC-09")
    void shouldOpenEachListedPersonWithTheSameRepresentation() throws Exception {
        createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        createAsAdmin("Grace", "Murray", "1980-05-17", null);

        var tree = json.readTree(
                list(REGISTERED).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2, tree.size());
        for (var item : tree) {
            String detail = read(item.get("id").asText(), REGISTERED)
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertEquals(item, json.readTree(detail));
        }
    }
}
