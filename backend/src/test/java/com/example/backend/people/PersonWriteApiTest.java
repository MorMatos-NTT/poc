package com.example.backend.people;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** US-008: {@code POST /people} and {@code PUT /people/{id}} (success paths, authorization, existence). */
class PersonWriteApiTest extends PeopleApiTestSupport {

    // ---- authentication and authorization -------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-04")
    void shouldReturn401WithoutSessionOnWritesAndChangeNothing() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", null);

        create(validBody(), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        update(Long.toString(id), validBody(), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        assertEquals(1, rowCount());
        assertEquals("Ada", jdbc.queryForObject("SELECT name FROM person WHERE id = ?", String.class, id));
        assertEquals(LocalDate.parse("1815-12-10"),
                jdbc.queryForObject("SELECT date_of_birth FROM person WHERE id = ?", LocalDate.class, id));
        assertEquals(null, jdbc.queryForObject("SELECT date_of_death FROM person WHERE id = ?", LocalDate.class, id));
    }

    @Test
    @Tag("US-008/AC-06")
    void shouldReturn403ForRegisteredOnPostAndPutEvenWithValidBodyAndChangeNothing() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", null);

        create(validBody(), REGISTERED)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        update(Long.toString(id), body("Changed", "Changed", "1900-01-01", null), REGISTERED)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        create(validBody(), NO_ROLE).andExpect(status().isForbidden());
        update(Long.toString(id), validBody(), OTHER_ROLE).andExpect(status().isForbidden());

        assertEquals(1, rowCount());
        assertEquals("Ada", jdbc.queryForObject("SELECT name FROM person WHERE id = ?", String.class, id));
    }

    @Test
    @Tag("US-008/AC-06")
    void shouldCheckAuthorizationBeforeBodyValidationAndExistence() throws Exception {
        create("not json", REGISTERED).andExpect(status().isForbidden());
        update("abc", "not json", REGISTERED).andExpect(status().isForbidden());
        update("424242", validBody(), REGISTERED).andExpect(status().isForbidden());
    }

    // ---- create ---------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-07")
    void shouldCreatePersonAndReturnItWithLocationHeader() throws Exception {
        MvcResult created = create(validBody(), ADMIN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.surname").value("Lovelace"))
                .andExpect(jsonPath("$.dateOfBirth").value("1815-12-10"))
                .andExpect(jsonPath("$.dateOfDeath").value("1852-11-27"))
                .andReturn();

        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        assertEquals("/people/" + id, created.getResponse().getHeader("Location"));

        String afterwards = read(Long.toString(id), REGISTERED).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(json.readTree(created.getResponse().getContentAsString()), json.readTree(afterwards));
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldIgnoreAnIdSentInTheBodyAndUnknownProperties() throws Exception {
        create(
                        "{\"id\":999,\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\","
                                + "\"nickname\":\"x\"}",
                        ADMIN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(999)))
                .andExpect(jsonPath("$.*", hasSize(5)));
        assertEquals(1, rowCount());
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldStoreTextAsSentWithoutTrimming() throws Exception {
        create(body(" Ada ", "Love lace", "1815-12-10", null), ADMIN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(" Ada "))
                .andExpect(jsonPath("$.surname").value("Love lace"));
    }

    @Test
    @Tag("US-008/AC-08")
    void shouldCreatePersonWithNullDateOfDeathWhenOmittedOrNull() throws Exception {
        for (String body : new String[] {
            "{\"name\":\"Grace\",\"surname\":\"Murray\",\"dateOfBirth\":\"1980-05-17\"}",
            body("Grace", "Murray", "1980-05-17", null)
        }) {
            MvcResult created = create(body, ADMIN)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.dateOfDeath").hasJsonPath())
                    .andExpect(jsonPath("$.dateOfDeath").value(nullValue()))
                    .andReturn();
            String id = json.readTree(created.getResponse().getContentAsString()).get("id").asText();

            read(id, REGISTERED)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dateOfDeath").hasJsonPath())
                    .andExpect(jsonPath("$.dateOfDeath").value(nullValue()));
        }
    }

    @Test
    @Tag("US-008/AC-17")
    void shouldAllowDuplicatePeopleWithDifferentIds() throws Exception {
        long first = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        long second = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        long third = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        assertEquals(3, java.util.Set.of(first, second, third).size());
        assertEquals(3, rowCount());
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldAcceptAnAdministratorWhoAlsoHoldsRegistered() throws Exception {
        create(validBody(), ADMIN_AND_REGISTERED).andExpect(status().isCreated());
    }

    // ---- update ---------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-09")
    void shouldReplaceAllValuesKeepTheIdAndPersistThem() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        update(Long.toString(id), body("Ada", "King", "1815-12-11", "1852-11-28"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.surname").value("King"))
                .andExpect(jsonPath("$.dateOfBirth").value("1815-12-11"))
                .andExpect(jsonPath("$.dateOfDeath").value("1852-11-28"));

        read(Long.toString(id), REGISTERED)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.surname").value("King"))
                .andExpect(jsonPath("$.dateOfBirth").value("1815-12-11"))
                .andExpect(jsonPath("$.dateOfDeath").value("1852-11-28"));
        assertEquals(1, rowCount());
    }

    @Test
    @Tag("US-008/AC-09")
    void shouldClearDateOfDeathWhenOmittedOrNullOnUpdate() throws Exception {
        for (String body : new String[] {
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}",
            body("Ada", "Lovelace", "1815-12-10", null)
        }) {
            long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");

            update(Long.toString(id), body, ADMIN)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dateOfDeath").hasJsonPath())
                    .andExpect(jsonPath("$.dateOfDeath").value(nullValue()));
            read(Long.toString(id), REGISTERED)
                    .andExpect(jsonPath("$.dateOfDeath").hasJsonPath())
                    .andExpect(jsonPath("$.dateOfDeath").value(nullValue()));
        }
    }

    @Test
    @Tag("US-008/AC-10")
    void shouldReturn404OnUpdateOfUnknownIdAndNotCreateAPerson() throws Exception {
        update("424242", validBody(), ADMIN)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));

        assertEquals(0, rowCount());
    }

    @Test
    @Tag("US-008/AC-10")
    void shouldReturn400NotMissingWhenAnInvalidBodyIsSentToAnUnknownId() throws Exception {
        update("424242", body("", "Lovelace", "1815-12-10", null), ADMIN)
                .andExpect(validationFailed("name", "REQUIRED"));
        assertEquals(0, rowCount());
    }
}
