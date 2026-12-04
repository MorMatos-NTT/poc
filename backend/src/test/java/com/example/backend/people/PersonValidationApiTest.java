package com.example.backend.people;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * US-008: request validation of {@code POST /people} and {@code PUT /people/{id}} (400 responses). Every case runs
 * against both operations and verifies that the stored data is unchanged.
 */
class PersonValidationApiTest extends PeopleApiTestSupport {

    private static final String YESTERDAY = FixedClockTestConfig.YESTERDAY;
    private static final String TODAY = FixedClockTestConfig.TODAY;
    private static final String TOMORROW = FixedClockTestConfig.TOMORROW;

    /** Persistent state used by the PUT runs: one existing person with a known date of death. */
    private long existingId;

    /** Sends {@code rawBody} with POST and with PUT; each must satisfy {@code expected} and leave data unchanged. */
    private void assertRejectedByBothOperations(String rawBody, ResultMatcher expected) throws Exception {
        existingId = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        List<Map<String, Object>> before = jdbc.queryForList("SELECT * FROM person ORDER BY id");

        create(rawBody, ADMIN).andExpect(expected);
        update(Long.toString(existingId), rawBody, ADMIN).andExpect(expected);

        assertEquals(before, jdbc.queryForList("SELECT * FROM person ORDER BY id"), "data must be unchanged");
    }

    private void assertAcceptedByBothOperations(String rawBody) throws Exception {
        existingId = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        create(rawBody, ADMIN).andExpect(status().isCreated());
        update(Long.toString(existingId), rawBody, ADMIN).andExpect(status().isOk());
    }

    private static String raw(String name, String surname, String dob, String dod) {
        return "{\"name\":" + name + ",\"surname\":" + surname + ",\"dateOfBirth\":" + dob + ",\"dateOfDeath\":" + dod
                + "}";
    }

    // ---- AC-11 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-11")
    void shouldReportRequiredWhenNameIsMissingNullOrBlank() throws Exception {
        String[] names = {null, "null", "\"\"", "\"   \"", "\"\\t\\n\""};
        for (String name : names) {
            String body = name == null
                    ? "{\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}"
                    : raw(name, "\"Lovelace\"", "\"1815-12-10\"", "null");
            assertRejectedByBothOperations(body, validationFailed("name", "REQUIRED"));
        }
    }

    @Test
    @Tag("US-008/AC-11")
    void shouldReportRequiredWhenSurnameIsMissingNullOrBlank() throws Exception {
        String[] surnames = {null, "null", "\"\"", "\"   \""};
        for (String surname : surnames) {
            String body = surname == null
                    ? "{\"name\":\"Ada\",\"dateOfBirth\":\"1815-12-10\"}"
                    : raw("\"Ada\"", surname, "\"1815-12-10\"", "null");
            assertRejectedByBothOperations(body, validationFailed("surname", "REQUIRED"));
        }
    }

    // ---- AC-12 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-12")
    void shouldReportTooLongForMoreThan50CodePoints() throws Exception {
        String tooLong = "a".repeat(51);
        assertRejectedByBothOperations(
                raw("\"" + tooLong + "\"", "\"Lovelace\"", "\"1815-12-10\"", "null"),
                validationFailed("name", "TOO_LONG"));
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"" + tooLong + "\"", "\"1815-12-10\"", "null"),
                validationFailed("surname", "TOO_LONG"));
    }

    @Test
    @Tag("US-008/AC-12")
    void shouldCountCodePointsNotUtf16UnitsWhenTooLong() throws Exception {
        String fiftyOneEmoji = "\uD83D\uDE00".repeat(51); // 51 code points, 102 UTF-16 units
        assertRejectedByBothOperations(
                raw("\"" + fiftyOneEmoji + "\"", "\"Lovelace\"", "\"1815-12-10\"", "null"),
                validationFailed("name", "TOO_LONG"));
    }

    @Test
    @Tag("US-008/AC-12")
    void shouldAcceptExactly50CodePointsEvenWhenTheyExceed50Utf16UnitsAndBytes() throws Exception {
        String fiftyEmoji = "\uD83D\uDE00".repeat(50); // 50 code points, 100 UTF-16 units, 200 UTF-8 bytes
        assertAcceptedByBothOperations(
                raw("\"" + fiftyEmoji + "\"", "\"" + fiftyEmoji + "\"", "\"1815-12-10\"", "null"));

        create(body(fiftyEmoji, "x".repeat(50), "1815-12-10", null), ADMIN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(fiftyEmoji))
                .andExpect(jsonPath("$.surname").value("x".repeat(50)));
    }

    // ---- AC-13 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-13")
    void shouldReportRequiredWhenDateOfBirthIsMissingOrNull() throws Exception {
        assertRejectedByBothOperations(
                "{\"name\":\"Ada\",\"surname\":\"Lovelace\"}", validationFailed("dateOfBirth", "REQUIRED"));
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"Lovelace\"", "null", "null"), validationFailed("dateOfBirth", "REQUIRED"));
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldReportInvalidFormatForDateStringsThatAreNotIsoCalendarDates() throws Exception {
        String[] invalid = {
            "2020-13-40", "10/05/2020", "2020-02-30", "2021-02-29", "2020-1-5", "20200510", "2020-05-10T10:00:00",
            "2020-05-10T10:00:00Z", "2020-05-10 ", " 2020-05-10", "", "tomorrow", "+12020-05-10", "\u0662\u0660\u0662\u0660-05-10"
        };
        for (String value : invalid) {
            assertRejectedByBothOperations(
                    raw("\"Ada\"", "\"Lovelace\"", "\"" + value + "\"", "null"),
                    validationFailed("dateOfBirth", "INVALID_FORMAT"));
            assertRejectedByBothOperations(
                    raw("\"Ada\"", "\"Lovelace\"", "\"1815-12-10\"", "\"" + value + "\""),
                    validationFailed("dateOfDeath", "INVALID_FORMAT"));
        }
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldAcceptLeapDay() throws Exception {
        assertAcceptedByBothOperations(raw("\"Ada\"", "\"Lovelace\"", "\"2020-02-29\"", "null"));
    }

    // ---- AC-14 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-14")
    void shouldRejectDateOfBirthTodayOrLater() throws Exception {
        for (String dob : new String[] {TODAY, TOMORROW, "2999-01-01"}) {
            assertRejectedByBothOperations(
                    raw("\"Ada\"", "\"Lovelace\"", "\"" + dob + "\"", "null"),
                    validationFailed("dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY"));
        }
    }

    @Test
    @Tag("US-008/AC-14")
    void shouldAcceptDateOfBirthYesterday() throws Exception {
        assertAcceptedByBothOperations(raw("\"Ada\"", "\"Lovelace\"", "\"" + YESTERDAY + "\"", "null"));
    }

    // ---- AC-15 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-15")
    void shouldRejectDateOfBirthAfterDateOfDeath() throws Exception {
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"Lovelace\"", "\"1900-01-02\"", "\"1900-01-01\""),
                validationFailed("dateOfBirth", "DATE_OF_BIRTH_AFTER_DATE_OF_DEATH"));
    }

    @Test
    @Tag("US-008/AC-15")
    void shouldAcceptEqualBirthAndDeathDates() throws Exception {
        assertAcceptedByBothOperations(raw("\"Ada\"", "\"Lovelace\"", "\"1900-01-01\"", "\"1900-01-01\""));
    }

    @Test
    @Tag("US-008/AC-15")
    void shouldSkipTheDateOrderComparisonWhenDeathIsAbsentOrAnyDateIsInvalid() throws Exception {
        assertAcceptedByBothOperations(raw("\"Ada\"", "\"Lovelace\"", "\"1900-01-02\"", "null"));
        assertAcceptedByBothOperations("{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1900-01-02\"}");
        // an invalid date on either side yields only that field's INVALID_FORMAT, never the comparison error
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"Lovelace\"", "\"1900-01-02\"", "\"nope\""),
                validationFailed("dateOfDeath", "INVALID_FORMAT"));
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"Lovelace\"", "\"nope\"", "\"1900-01-01\""),
                validationFailed("dateOfBirth", "INVALID_FORMAT"));
    }

    @Test
    @Tag("US-008/AC-15")
    void shouldAcceptAFutureDateOfDeath() throws Exception {
        assertAcceptedByBothOperations(raw("\"Ada\"", "\"Lovelace\"", "\"1900-01-01\"", "\"" + TOMORROW + "\""));
    }

    // ---- AC-16 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-16")
    void shouldListEveryInvalidFieldOnceInTheFixedFieldOrder() throws Exception {
        // body order is reversed on purpose; name REQUIRED, surname TOO_LONG, birth after death, death invalid
        String reversed = "{\"dateOfDeath\":\"1900-01-01\",\"dateOfBirth\":\"1900-01-02\","
                + "\"surname\":\"" + "s".repeat(51) + "\"}";
        assertRejectedByBothOperations(reversed, validationFailed(
                "name", "REQUIRED",
                "surname", "TOO_LONG",
                "dateOfBirth", "DATE_OF_BIRTH_AFTER_DATE_OF_DEATH"));
    }

    @Test
    @Tag("US-008/AC-16")
    void shouldReportAllFourFieldsWhenAllAreInvalid() throws Exception {
        String body = "{\"dateOfDeath\":\"bad\",\"dateOfBirth\":\"bad\",\"surname\":\"\",\"name\":\"" + "n".repeat(51)
                + "\"}";
        assertRejectedByBothOperations(body, validationFailed(
                "name", "TOO_LONG",
                "surname", "REQUIRED",
                "dateOfBirth", "INVALID_FORMAT",
                "dateOfDeath", "INVALID_FORMAT"));
    }

    @Test
    @Tag("US-008/AC-16")
    void shouldApplyTheFirstFailingCheckPerFieldOnly() throws Exception {
        // birth is today AND after death: only the not-before-today error is reported (precedence per field)
        assertRejectedByBothOperations(
                raw("\"Ada\"", "\"Lovelace\"", "\"" + TODAY + "\"", "\"1900-01-01\""),
                validationFailed("dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY"));
        // blank and too long cannot both apply: whitespace-only is REQUIRED
        assertRejectedByBothOperations(
                raw("\" \"", "\"Lovelace\"", "\"1815-12-10\"", "null"), validationFailed("name", "REQUIRED"));
    }

    @Test
    @Tag("US-008/AC-16")
    void shouldReturnCodesOnlyInTheErrorBody() throws Exception {
        create(raw("\"\"", "\"\"", "null", "\"bad\""), ADMIN)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.*", org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath("$.fieldErrors[0].*", org.hamcrest.Matchers.hasSize(2)));
    }

    // ---- AC-18 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-18")
    void shouldReturnMalformedRequestForUnreadableJson() throws Exception {
        String[] unreadable = {"", "not json", "{", "{\"name\":\"Ada\"", "{\"name\":\"Ada\"} trailing", "[]",
            "\"text\"", "42", "null", "[{\"name\":\"Ada\"}]"};
        for (String body : unreadable) {
            assertRejectedByBothOperations(body, malformed());
        }
    }

    @Test
    @Tag("US-008/AC-18")
    void shouldReturnMalformedRequestForAWrongJsonTypeInAnyField() throws Exception {
        String[] wrongValues = {"42", "1.5", "true", "false", "{}", "{\"a\":1}", "[]", "[\"x\"]"};
        String[] fields = {"name", "surname", "dateOfBirth", "dateOfDeath"};
        for (String field : fields) {
            for (String wrong : wrongValues) {
                String name = field.equals("name") ? wrong : "\"Ada\"";
                String surname = field.equals("surname") ? wrong : "\"Lovelace\"";
                String dob = field.equals("dateOfBirth") ? wrong : "\"1815-12-10\"";
                String dod = field.equals("dateOfDeath") ? wrong : "null";
                assertRejectedByBothOperations(raw(name, surname, dob, dod), malformed());
            }
        }
    }

    @Test
    @Tag("US-008/AC-18")
    void shouldPreferMalformedRequestOverFieldErrorsWhenBothApply() throws Exception {
        assertRejectedByBothOperations(
                "{\"name\":\"\",\"surname\":7,\"dateOfBirth\":\"bad\"}", malformed());
    }

    @Test
    @Tag("US-008/AC-18")
    void shouldReturnMalformedRequestForAMissingBody() throws Exception {
        existingId = createAsAdmin("Ada", "Lovelace", "1815-12-10", null);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/people").with(ADMIN))
                .andExpect(malformed());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/people/{id}", existingId).with(ADMIN))
                .andExpect(malformed());
    }

    // ---- AC-19 ----------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-19")
    void shouldReturn400MalformedForANonInt64IdOnUpdateBeforeTheBodyIsValidated() throws Exception {
        for (String id : new String[] {"abc", "1.5", "9223372036854775808", "-9223372036854775809"}) {
            update(id, validBody(), ADMIN).andExpect(malformed());
            // the id check precedes body validation: an invalid body does not change the outcome
            update(id, "{\"name\":\"\"}", ADMIN).andExpect(malformed());
            update(id, "not json", ADMIN).andExpect(malformed());
        }
        assertEquals(0, rowCount());
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldCheckAuthorizationBeforeThePathIdOnUpdate() throws Exception {
        update("abc", validBody(), null).andExpect(status().isUnauthorized());
        update("abc", validBody(), REGISTERED).andExpect(status().isForbidden());
    }
}
