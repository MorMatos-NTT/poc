package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

/** US-008: POST /people (success and authorization paths; validation is in PersonValidationAcceptanceTest). */
class CreatePersonAcceptanceTest extends AbstractPeopleAcceptanceTest {

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous POST gets 401 UNAUTHENTICATED and creates nothing")
    void shouldRejectAnonymousPostAndCreateNothing() throws Exception {
        expectError(post(PersonBody.valid().json(), null), 401, "UNAUTHENTICATED");

        assertThat(listAs(admin())).isEmpty();
    }

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous POST with an invalid body gets 401, not 400")
    void shouldCheckAuthenticationBeforeBodyValidationOnPost() throws Exception {
        expectError(post(PersonBody.valid().str("name", "").json(), null), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 Registered POST with a valid body gets 403 FORBIDDEN and creates nothing")
    void shouldRejectPostForRegisteredAndCreateNothing() throws Exception {
        expectError(post(PersonBody.valid().json(), registered()), 403, "FORBIDDEN");

        assertThat(listAs(admin())).isEmpty();
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 A session without the OSMDbAdmin role gets 403 on POST")
    void shouldRejectPostForUnrelatedRoleAndForNoRole() throws Exception {
        expectError(post(PersonBody.valid().json(), otherRole()), 403, "FORBIDDEN");
        expectError(post(PersonBody.valid().json(), noRole()), 403, "FORBIDDEN");

        assertThat(listAs(admin())).isEmpty();
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 The 403 check runs before body validation on POST")
    void shouldCheckAuthorizationBeforeBodyValidationOnPost() throws Exception {
        expectError(post(PersonBody.valid().str("name", "").json(), registered()), 403, "FORBIDDEN");
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 OSMDbAdmin creates a person: 201, Location /people/{id}, body with the submitted values")
    void shouldCreatePersonWithLocationAndBody() throws Exception {
        ResultActions result = expectJson(post(PersonBody.of("Ada", "Lovelace", "1815-12-10", "1852-11-27").json(), admin()), 201);

        Map<String, Object> created = asMap(result);
        long id = idOf(created);

        assertPerson(created, "Ada", "Lovelace", "1815-12-10", "1852-11-27");
        result.andExpect(header().string("Location", "/people/" + id));
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 A following GET /people/{id} returns the created person")
    void shouldReadBackTheCreatedPerson() throws Exception {
        Map<String, Object> created = createPerson(PersonBody.of("Ada", "Lovelace", "1815-12-10", "1852-11-27"));

        Map<String, Object> read = asMap(expectJson(get("/people/{id}", registered(), idOf(created)), 200));

        assertThat(read).isEqualTo(created);
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 The Location header leads to the created person")
    void shouldReturnLocationThatResolvesToTheCreatedPerson() throws Exception {
        ResultActions result = post(PersonBody.valid().json(), admin());
        String location = result.andReturn().getResponse().getHeader("Location");
        Map<String, Object> created = asMap(result);

        assertThat(location).startsWith("/people/");
        assertThat(asMap(expectJson(get(location, registered()), 200))).isEqualTo(created);
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 Text with non-ASCII and supplementary characters is stored as sent")
    void shouldStoreUnicodeTextAsSent() throws Exception {
        String name = "Zo\u00EB \uD83D\uDE00";
        String surname = "\u00D1and\u00FA";
        long id = createPersonId(name, surname, "1990-01-01", null);

        Map<String, Object> read = asMap(expectJson(get("/people/{id}", registered(), id), 200));

        assertPerson(read, name, surname, "1990-01-01", null);
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 An id in the request body is ignored; the id is server-generated")
    void shouldIgnoreIdInCreateBody() throws Exception {
        Map<String, Object> created = createPerson(PersonBody.valid().raw("id", "424242"));

        assertThat(idOf(created)).isNotEqualTo(424242L);
        expectError(get("/people/{id}", registered(), 424242), 404, "PERSON_NOT_FOUND");
    }

    @Test
    @Tag("US-008/AC-07")
    @DisplayName("US-008/AC-07 The created person appears in the list")
    void shouldListTheCreatedPerson() throws Exception {
        Map<String, Object> created = createPerson(PersonBody.valid());

        assertThat(listAs(registered())).containsExactly(created);
    }

    @ParameterizedTest(name = "US-008/AC-08 POST with dateOfDeath {0} stores an unknown date of death")
    @Tag("US-008/AC-08")
    @ValueSource(strings = {"omitted", "null"})
    void shouldCreatePersonWithUnknownDateOfDeath(String variant) throws Exception {
        PersonBody body = PersonBody.valid();
        if (variant.equals("omitted")) {
            body.omit("dateOfDeath");
        } else {
            body.nul("dateOfDeath");
        }

        ResultActions result = expectJson(post(body.json(), admin()), 201);
        Map<String, Object> created = asMap(result);

        assertPerson(created, "Ada", "Lovelace", "1815-12-10", null);
        Map<String, Object> read = asMap(expectJson(get("/people/{id}", registered(), idOf(created)), 200));
        assertPerson(read, "Ada", "Lovelace", "1815-12-10", null);
        List<Map<String, Object>> list = listAs(registered());
        assertThat(list).hasSize(1);
        assertThat(list.get(0)).containsKey("dateOfDeath");
        assertThat(list.get(0).get("dateOfDeath")).isNull();
    }

    @Test
    @Tag("US-008/AC-17")
    @DisplayName("US-008/AC-17 Posting the same valid values twice creates two people with different ids")
    void shouldAllowDuplicatePeople() throws Exception {
        PersonBody body = PersonBody.of("Grace", "Murray", "1980-05-17", null);

        long first = createPersonId(body);
        long second = createPersonId(body);

        assertThat(first).isNotEqualTo(second);
        assertThat(listAs(registered())).hasSize(2);
    }
}
