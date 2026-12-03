package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** US-008: GET /people/{id}. */
class GetPersonAcceptanceTest extends AbstractPeopleAcceptanceTest {

    @Test
    @Tag("US-008/AC-01")
    @DisplayName("US-008/AC-01 Registered reads a person with a known date of death")
    void shouldReturnPersonWithDateOfDeathForRegistered() throws Exception {
        long id = createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        Map<String, Object> person = asMap(expectJson(get("/people/{id}", registered(), id), 200));

        assertPerson(person, "Ada", "Lovelace", "1815-12-10", "1852-11-27");
        assertThat(idOf(person)).isEqualTo(id);
    }

    @Test
    @Tag("US-008/AC-01")
    @DisplayName("US-008/AC-01 Registered reads a person with an unknown date of death as explicit null")
    void shouldReturnPersonWithNullDateOfDeathForRegistered() throws Exception {
        long id = createPersonId("Grace", "Murray", "1980-05-17", null);

        Map<String, Object> person = asMap(expectJson(get("/people/{id}", registered(), id), 200));

        assertPerson(person, "Grace", "Murray", "1980-05-17", null);
        assertThat(idOf(person)).isEqualTo(id);
    }

    @Test
    @Tag("US-008/AC-02")
    @DisplayName("US-008/AC-02 OSMDbAdmin without Registered reads the same content as Registered")
    void shouldReturnSamePersonForAdminAsForRegistered() throws Exception {
        long id = createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        String asAdmin = text(expectJson(get("/people/{id}", admin(), id), 200));
        String asRegistered = text(expectJson(get("/people/{id}", registered(), id), 200));

        assertThat(asAdmin).isEqualTo(asRegistered);
    }

    @ParameterizedTest(name = "US-008/AC-03 unknown id {0} returns 404 PERSON_NOT_FOUND")
    @Tag("US-008/AC-03")
    @ValueSource(strings = {"999999", "0", "-1", MAX_ID})
    void shouldReturnNotFoundForUnknownIdAsRegistered(String id) throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);

        expectError(get("/people/{id}", registered(), id), 404, "PERSON_NOT_FOUND");
    }

    @Test
    @Tag("US-008/AC-03")
    @DisplayName("US-008/AC-03 OSMDbAdmin also gets 404 PERSON_NOT_FOUND for an unknown id")
    void shouldReturnNotFoundForUnknownIdAsAdmin() throws Exception {
        expectError(get("/people/{id}", admin(), 12345), 404, "PERSON_NOT_FOUND");
    }

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous GET /people/{id} gets 401 UNAUTHENTICATED")
    void shouldRejectAnonymousGet() throws Exception {
        long id = createPersonId("Grace", "Murray", "1980-05-17", null);

        expectError(get("/people/{id}", null, id), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous GET of an unknown id gets 401, not 404")
    void shouldRejectAnonymousGetOfUnknownIdWith401() throws Exception {
        expectError(get("/people/{id}", null, 999999), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-008/AC-05")
    @DisplayName("US-008/AC-05 A session with an unrelated role gets 403 FORBIDDEN")
    void shouldRejectGetForUnrelatedRole() throws Exception {
        long id = createPersonId("Grace", "Murray", "1980-05-17", null);

        expectError(get("/people/{id}", otherRole(), id), 403, "FORBIDDEN");
    }

    @Test
    @Tag("US-008/AC-05")
    @DisplayName("US-008/AC-05 A session without any role gets 403, also for an unknown id")
    void shouldRejectGetForSessionWithoutRolesBeforeExistenceCheck() throws Exception {
        expectError(get("/people/{id}", noRole(), 999999), 403, "FORBIDDEN");
    }

    @ParameterizedTest(name = "US-008/AC-19 Registered GET with id \"{0}\" returns 400 MALFORMED_REQUEST")
    @Tag("US-008/AC-19")
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808", "-9223372036854775809"})
    void shouldRejectMalformedIdOnGetAsRegistered(String id) throws Exception {
        expectError(get("/people/{id}", registered(), id), 400, "MALFORMED_REQUEST");
    }

    @ParameterizedTest(name = "US-008/AC-19 OSMDbAdmin GET with id \"{0}\" returns 400 MALFORMED_REQUEST")
    @Tag("US-008/AC-19")
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808"})
    void shouldRejectMalformedIdOnGetAsAdmin(String id) throws Exception {
        expectError(get("/people/{id}", admin(), id), 400, "MALFORMED_REQUEST");
    }

    @Test
    @Tag("US-008/AC-19")
    @DisplayName("US-008/AC-19 The 401 check runs before the malformed id check on GET")
    void shouldCheckAuthenticationBeforeMalformedIdOnGet() throws Exception {
        expectError(get("/people/{id}", null, "abc"), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-008/AC-19")
    @DisplayName("US-008/AC-19 The 403 check runs before the malformed id check on GET")
    void shouldCheckAuthorizationBeforeMalformedIdOnGet() throws Exception {
        expectError(get("/people/{id}", otherRole(), "abc"), 403, "FORBIDDEN");
    }
}
