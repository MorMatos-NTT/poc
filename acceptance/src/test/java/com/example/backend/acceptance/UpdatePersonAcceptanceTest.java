package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** US-008: PUT /people/{id} (success, authorization, existence and id checks; validation is in PersonValidationAcceptanceTest). */
class UpdatePersonAcceptanceTest extends AbstractPeopleAcceptanceTest {

    private long existing() throws Exception {
        return createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");
    }

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous PUT gets 401 UNAUTHENTICATED and changes nothing")
    void shouldRejectAnonymousPutAndChangeNothing() throws Exception {
        long id = existing();
        String before = snapshot();

        expectError(put(id, PersonBody.of("Ada", "King", "1815-12-10", null).json(), null), 401, "UNAUTHENTICATED");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-04")
    @DisplayName("US-008/AC-04 Anonymous PUT of an unknown id or with an invalid body gets 401")
    void shouldCheckAuthenticationBeforeExistenceAndValidationOnPut() throws Exception {
        expectError(put(999999, PersonBody.valid().json(), null), 401, "UNAUTHENTICATED");
        expectError(put(existing(), PersonBody.valid().str("name", "").json(), null), 401, "UNAUTHENTICATED");
        expectError(put("abc", PersonBody.valid().json(), null), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 Registered PUT with a valid body gets 403 FORBIDDEN and changes nothing")
    void shouldRejectPutForRegisteredAndChangeNothing() throws Exception {
        long id = existing();
        String before = snapshot();

        expectError(put(id, PersonBody.of("Ada", "King", "1815-12-10", null).json(), registered()), 403, "FORBIDDEN");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 A session without the OSMDbAdmin role gets 403 on PUT")
    void shouldRejectPutForUnrelatedRoleAndForNoRole() throws Exception {
        long id = existing();
        String before = snapshot();

        expectError(put(id, PersonBody.valid().json(), otherRole()), 403, "FORBIDDEN");
        expectError(put(id, PersonBody.valid().json(), noRole()), 403, "FORBIDDEN");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-06")
    @DisplayName("US-008/AC-06 The 403 check runs before body validation, the id check and the existence check on PUT")
    void shouldCheckAuthorizationBeforeValidationIdAndExistenceOnPut() throws Exception {
        long id = existing();

        expectError(put(id, PersonBody.valid().str("name", "").json(), registered()), 403, "FORBIDDEN");
        expectError(put(999999, PersonBody.valid().json(), registered()), 403, "FORBIDDEN");
        expectError(put("abc", PersonBody.valid().json(), registered()), 403, "FORBIDDEN");
    }

    @Test
    @Tag("US-008/AC-09")
    @DisplayName("US-008/AC-09 OSMDbAdmin replaces all fields: 200, same id, submitted values")
    void shouldReplaceAllFieldsKeepingTheId() throws Exception {
        long id = existing();

        Map<String, Object> updated = asMap(expectJson(
                put(id, PersonBody.of("Augusta", "King", "1815-12-11", "1852-11-28").json(), admin()), 200));

        assertPerson(updated, "Augusta", "King", "1815-12-11", "1852-11-28");
        assertThat(idOf(updated)).isEqualTo(id);
    }

    @Test
    @Tag("US-008/AC-09")
    @DisplayName("US-008/AC-09 A following GET returns the updated data and no person is added")
    void shouldReadBackTheUpdatedPersonWithoutCreatingAnother() throws Exception {
        long id = existing();

        Map<String, Object> updated = asMap(expectJson(
                put(id, PersonBody.of("Augusta", "King", "1815-12-11", "1852-11-28").json(), admin()), 200));

        assertThat(asMap(expectJson(get("/people/{id}", registered(), id), 200))).isEqualTo(updated);
        assertThat(listAs(registered())).containsExactly(updated);
    }

    @ParameterizedTest(name = "US-008/AC-09 PUT with dateOfDeath {0} clears the stored date of death")
    @Tag("US-008/AC-09")
    @ValueSource(strings = {"omitted", "null"})
    void shouldClearDateOfDeathWhenOmittedOrNull(String variant) throws Exception {
        long id = existing();
        PersonBody body = PersonBody.of("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        if (variant.equals("omitted")) {
            body.omit("dateOfDeath");
        } else {
            body.nul("dateOfDeath");
        }

        assertPerson(asMap(expectJson(put(id, body.json(), admin()), 200)), "Ada", "Lovelace", "1815-12-10", null);
        assertPerson(asMap(expectJson(get("/people/{id}", registered(), id), 200)), "Ada", "Lovelace", "1815-12-10", null);
    }

    @Test
    @Tag("US-008/AC-09")
    @DisplayName("US-008/AC-09 PUT can set a date of death that was unknown")
    void shouldSetDateOfDeathPreviouslyUnknown() throws Exception {
        long id = createPersonId("Grace", "Murray", "1980-05-17", null);

        Map<String, Object> updated = asMap(expectJson(
                put(id, PersonBody.of("Grace", "Murray", "1980-05-17", "2020-01-01").json(), admin()), 200));

        assertPerson(updated, "Grace", "Murray", "1980-05-17", "2020-01-01");
    }

    @Test
    @Tag("US-008/AC-09")
    @DisplayName("US-008/AC-09 An id in the request body is ignored; the path id is kept")
    void shouldIgnoreIdInUpdateBody() throws Exception {
        long id = existing();
        long other = createPersonId("Grace", "Murray", "1980-05-17", null);

        Map<String, Object> updated = asMap(expectJson(
                put(id, PersonBody.valid().raw("id", String.valueOf(other)).json(), admin()), 200));

        assertThat(idOf(updated)).isEqualTo(id);
        assertPerson(asMap(expectJson(get("/people/{id}", registered(), other), 200)),
                "Grace", "Murray", "1980-05-17", null);
    }

    @Test
    @Tag("US-008/AC-09")
    @DisplayName("US-008/AC-09 Updating one person leaves the others untouched")
    void shouldNotChangeOtherPeople() throws Exception {
        long id = existing();
        long other = createPersonId("Grace", "Murray", "1980-05-17", null);
        Map<String, Object> otherBefore = asMap(expectJson(get("/people/{id}", registered(), other), 200));

        expectJson(put(id, PersonBody.of("Augusta", "King", "1815-12-11", null).json(), admin()), 200);

        assertThat(asMap(expectJson(get("/people/{id}", registered(), other), 200))).isEqualTo(otherBefore);
    }

    @Test
    @Tag("US-008/AC-10")
    @DisplayName("US-008/AC-10 PUT of an unknown id gets 404 PERSON_NOT_FOUND and creates nothing")
    void shouldReturnNotFoundOnPutOfUnknownIdAndCreateNothing() throws Exception {
        expectError(put(999999, PersonBody.valid().json(), admin()), 404, "PERSON_NOT_FOUND");

        assertThat(listAs(admin())).isEmpty();
        expectError(get("/people/{id}", admin(), 999999), 404, "PERSON_NOT_FOUND");
    }

    @Test
    @Tag("US-008/AC-10")
    @DisplayName("US-008/AC-10 PUT of the largest int64 id that does not exist gets 404, not 400")
    void shouldReturnNotFoundOnPutOfMaxInt64Id() throws Exception {
        existing();

        expectError(put(MAX_ID, PersonBody.valid().json(), admin()), 404, "PERSON_NOT_FOUND");
    }

    @Test
    @Tag("US-008/AC-10")
    @DisplayName("US-008/AC-10 PUT does not touch existing people when the id is unknown")
    void shouldNotChangeExistingPeopleOnPutOfUnknownId() throws Exception {
        existing();
        String before = snapshot();

        expectError(put(999999, PersonBody.of("Other", "Person", "1990-01-01", null).json(), admin()),
                404, "PERSON_NOT_FOUND");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-11")
    @DisplayName("US-008/AC-11 Check order on PUT: an invalid body for an unknown id is 400, not 404")
    void shouldValidateBodyBeforeExistenceOnPut() throws Exception {
        expectValidation(put(999999, PersonBody.valid().str("name", "").json(), admin()), "name:REQUIRED");
    }

    @ParameterizedTest(name = "US-008/AC-19 OSMDbAdmin PUT with id \"{0}\" and a valid body returns 400 MALFORMED_REQUEST")
    @Tag("US-008/AC-19")
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808", "-9223372036854775809"})
    void shouldRejectMalformedIdOnPut(String id) throws Exception {
        existing();

        expectError(put(id, PersonBody.valid().json(), admin()), 400, "MALFORMED_REQUEST");
    }

    @Test
    @Tag("US-008/AC-19")
    @DisplayName("US-008/AC-19 A malformed id is checked before the body: an invalid body still gives MALFORMED_REQUEST")
    void shouldCheckMalformedIdBeforeBodyValidationOnPut() throws Exception {
        expectError(put("abc", PersonBody.valid().str("name", "").json(), admin()), 400, "MALFORMED_REQUEST");
        expectError(put("abc", "{not json", admin()), 400, "MALFORMED_REQUEST");
    }
}
