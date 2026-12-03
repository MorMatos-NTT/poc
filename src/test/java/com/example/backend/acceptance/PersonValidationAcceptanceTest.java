package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.ResultActions;

/** US-008: request validation on POST /people and PUT /people/{id}; every case runs for both operations. */
class PersonValidationAcceptanceTest extends AbstractPeopleAcceptanceTest {

    private static final String EMOJI = new String(Character.toChars(0x1F600));

    // ---- helpers ----

    /** Sends the body as OSMDbAdmin, expects exactly these field errors and proves that no data changed. */
    private void assertRejected(Op op, PersonBody body, String... fieldCodes) throws Exception {
        seed(op);
        String before = snapshot();

        expectValidation(send(op, body.json()), fieldCodes);

        assertThat(snapshot()).isEqualTo(before);
    }

    /** Sends the JSON as OSMDbAdmin, expects success and checks the response and a following read. */
    private void assertAccepted(Op op, String json, String name, String surname, String dob, String dod) throws Exception {
        seed(op);

        Map<String, Object> written = asMap(expectJson(send(op, json), successStatus(op)));

        assertPerson(written, name, surname, dob, dod);
        Map<String, Object> read = asMap(expectJson(get("/people/{id}", registered(), idOf(written)), 200));
        assertThat(read).isEqualTo(written);
    }

    private void assertMalformed(Op op, String json) throws Exception {
        seed(op);
        String before = snapshot();

        expectError(send(op, json), 400, "MALFORMED_REQUEST");

        assertThat(snapshot()).isEqualTo(before);
    }

    private static String repeat(String kind, int count) {
        return switch (kind) {
            case "ascii" -> "a".repeat(count);
            case "accented" -> "\u00E9".repeat(count);
            case "supplementary" -> EMOJI.repeat(count);
            default -> throw new IllegalArgumentException(kind);
        };
    }

    private static PersonBody withText(String field, String value) {
        return PersonBody.valid().str(field, value);
    }

    // ---- sources ----

    static Stream<Arguments> requiredTextCases() {
        List<Object[]> cases = new ArrayList<>();
        for (String field : List.of("name", "surname")) {
            for (String variant : List.of("missing", "null", "empty", "blank")) {
                cases.add(new Object[] {field, variant});
            }
        }
        return forEachOp(cases.toArray(new Object[0][]));
    }

    static Stream<Arguments> lengthCases() {
        List<Object[]> cases = new ArrayList<>();
        for (String field : List.of("name", "surname")) {
            for (String kind : List.of("ascii", "accented", "supplementary")) {
                for (String encoding : List.of("escaped", "utf8")) {
                    cases.add(new Object[] {field, kind, encoding});
                }
            }
        }
        return forEachOp(cases.toArray(new Object[0][]));
    }

    static Stream<Arguments> invalidDateCases() {
        List<Object[]> cases = new ArrayList<>();
        for (String field : List.of("dateOfBirth", "dateOfDeath")) {
            for (String value : List.of("2020-13-40", "10/05/2020", "2020-02-30", "2021-02-29", "2020-5-1",
                    "2020-05-10T10:00:00", "2020-05-10T10:00:00Z", "not a date")) {
                cases.add(new Object[] {field, value});
            }
        }
        return forEachOp(cases.toArray(new Object[0][]));
    }

    static Stream<Arguments> wrongTypeCases() {
        List<Object[]> cases = new ArrayList<>();
        for (String field : List.of("name", "surname", "dateOfBirth", "dateOfDeath")) {
            for (String raw : List.of("123", "1.5", "true", "{\"a\":\"b\"}", "[\"x\"]")) {
                cases.add(new Object[] {field, raw});
            }
        }
        return forEachOp(cases.toArray(new Object[0][]));
    }

    // ---- AC-11: REQUIRED text fields ----

    @ParameterizedTest(name = "US-008/AC-11 {0}: {1} {2} is REQUIRED")
    @Tag("US-008/AC-11")
    @MethodSource("requiredTextCases")
    void shouldRejectMissingNullOrBlankText(Op op, String field, String variant) throws Exception {
        PersonBody body = PersonBody.valid();
        switch (variant) {
            case "missing" -> body.omit(field);
            case "null" -> body.nul(field);
            case "empty" -> body.str(field, "");
            case "blank" -> body.str(field, "   ");
            default -> throw new IllegalArgumentException(variant);
        }

        assertRejected(op, body, field + ":REQUIRED");
    }

    // ---- AC-12: TOO_LONG, counted in Unicode code points ----

    @ParameterizedTest(name = "US-008/AC-12 {0}: {1} of 51 {2} characters ({3}) is TOO_LONG")
    @Tag("US-008/AC-12")
    @MethodSource("lengthCases")
    void shouldRejectTextOf51CodePoints(Op op, String field, String kind, String encoding) throws Exception {
        PersonBody body = withText(field, repeat(kind, 51));
        seed(op);
        String before = snapshot();

        expectValidation(send(op, encoding.equals("escaped") ? body.json() : body.jsonUtf8()), field + ":TOO_LONG");

        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest(name = "US-008/AC-12 {0}: {1} of exactly 50 {2} characters ({3}) is accepted")
    @Tag("US-008/AC-12")
    @MethodSource("lengthCases")
    void shouldAcceptTextOfExactly50CodePoints(Op op, String field, String kind, String encoding) throws Exception {
        String value = repeat(kind, 50);
        PersonBody body = withText(field, value);
        String name = field.equals("name") ? value : "Ada";
        String surname = field.equals("surname") ? value : "Lovelace";

        assertAccepted(op, encoding.equals("escaped") ? body.json() : body.jsonUtf8(), name, surname,
                "1815-12-10", "1852-11-27");
    }

    // ---- AC-13: REQUIRED and INVALID_FORMAT dates ----

    @ParameterizedTest(name = "US-008/AC-13 {0}: dateOfBirth {1} is REQUIRED")
    @Tag("US-008/AC-13")
    @MethodSource("requiredDateCases")
    void shouldRejectMissingOrNullDateOfBirth(Op op, String variant) throws Exception {
        PersonBody body = PersonBody.valid();
        if (variant.equals("missing")) {
            body.omit("dateOfBirth");
        } else {
            body.nul("dateOfBirth");
        }

        assertRejected(op, body, "dateOfBirth:REQUIRED");
    }

    static Stream<Arguments> requiredDateCases() {
        return forEachOp(new Object[] {"missing"}, new Object[] {"null"});
    }

    @ParameterizedTest(name = "US-008/AC-13 {0}: {1} \"{2}\" is INVALID_FORMAT")
    @Tag("US-008/AC-13")
    @MethodSource("invalidDateCases")
    void shouldRejectStringThatIsNotAnIsoDate(Op op, String field, String value) throws Exception {
        assertRejected(op, PersonBody.valid().str(field, value), field + ":INVALID_FORMAT");
    }

    // ---- AC-14: birth date must be before today (UTC) ----

    @ParameterizedTest(name = "US-008/AC-14 {0}: dateOfBirth {1} is DATE_OF_BIRTH_NOT_BEFORE_TODAY")
    @Tag("US-008/AC-14")
    @MethodSource("notBeforeTodayCases")
    void shouldRejectBirthDateTodayOrLater(Op op, String dateOfBirth) throws Exception {
        assertRejected(op, PersonBody.valid().str("dateOfBirth", dateOfBirth).omit("dateOfDeath"),
                "dateOfBirth:DATE_OF_BIRTH_NOT_BEFORE_TODAY");
    }

    static Stream<Arguments> notBeforeTodayCases() {
        return forEachOp(new Object[] {TODAY}, new Object[] {TOMORROW}, new Object[] {"2999-12-31"});
    }

    @ParameterizedTest
    @Tag("US-008/AC-14")
    @DisplayName("US-008/AC-14 A birth date of yesterday is accepted")
    @EnumSource(Op.class)
    void shouldAcceptBirthDateYesterday(Op op) throws Exception {
        assertAccepted(op, PersonBody.valid().str("dateOfBirth", YESTERDAY).omit("dateOfDeath").json(),
                "Ada", "Lovelace", YESTERDAY, null);
    }

    @ParameterizedTest
    @Tag("US-008/AC-14")
    @DisplayName("US-008/AC-14 One second before UTC midnight the server date is still 2026-12-03, so it is rejected")
    @EnumSource(Op.class)
    void shouldRejectBirthDateOfServerDateJustBeforeUtcMidnight(Op op) throws Exception {
        fixClock(Instant.parse("2026-12-03T23:59:59Z"));

        assertRejected(op, PersonBody.valid().str("dateOfBirth", TODAY).omit("dateOfDeath"),
                "dateOfBirth:DATE_OF_BIRTH_NOT_BEFORE_TODAY");
    }

    @ParameterizedTest
    @Tag("US-008/AC-14")
    @DisplayName("US-008/AC-14 At UTC midnight the server date moves on and the previous date is accepted")
    @EnumSource(Op.class)
    void shouldAcceptPreviousServerDateAtUtcMidnight(Op op) throws Exception {
        fixClock(Instant.parse("2026-12-04T00:00:00Z"));

        assertAccepted(op, PersonBody.valid().str("dateOfBirth", TODAY).omit("dateOfDeath").json(),
                "Ada", "Lovelace", TODAY, null);
    }

    // ---- AC-15: birth versus death ----

    @ParameterizedTest(name = "US-008/AC-15 {0}: birth {1} after death {2} is DATE_OF_BIRTH_AFTER_DATE_OF_DEATH")
    @Tag("US-008/AC-15")
    @MethodSource("birthAfterDeathCases")
    void shouldRejectBirthAfterDeath(Op op, String birth, String death) throws Exception {
        assertRejected(op, PersonBody.of("Ada", "Lovelace", birth, death),
                "dateOfBirth:DATE_OF_BIRTH_AFTER_DATE_OF_DEATH");
    }

    static Stream<Arguments> birthAfterDeathCases() {
        return forEachOp(new Object[] {"2000-01-02", "2000-01-01"}, new Object[] {"1900-01-01", "1800-01-01"});
    }

    @ParameterizedTest
    @Tag("US-008/AC-15")
    @DisplayName("US-008/AC-15 Equal birth and death dates are accepted")
    @EnumSource(Op.class)
    void shouldAcceptBirthEqualToDeath(Op op) throws Exception {
        assertAccepted(op, PersonBody.of("Ada", "Lovelace", "2000-01-01", "2000-01-01").json(),
                "Ada", "Lovelace", "2000-01-01", "2000-01-01");
    }

    @ParameterizedTest(name = "US-008/AC-15 {0}: the comparison is skipped when dateOfDeath is {1}")
    @Tag("US-008/AC-15")
    @MethodSource("requiredDateCases")
    void shouldSkipBirthDeathComparisonWhenDeathIsOmittedOrNull(Op op, String variant) throws Exception {
        PersonBody body = PersonBody.of("Ada", "Lovelace", "1815-12-10", null);
        if (variant.equals("missing")) {
            body.omit("dateOfDeath");
        }

        assertAccepted(op, body.json(), "Ada", "Lovelace", "1815-12-10", null);
    }

    @ParameterizedTest
    @Tag("US-008/AC-15")
    @DisplayName("US-008/AC-15 The comparison is skipped when dateOfDeath is invalid: only INVALID_FORMAT is reported")
    @EnumSource(Op.class)
    void shouldSkipComparisonWhenDeathIsInvalid(Op op) throws Exception {
        assertRejected(op, PersonBody.of("Ada", "Lovelace", "2000-01-01", "1999-13-01"),
                "dateOfDeath:INVALID_FORMAT");
    }

    @ParameterizedTest
    @Tag("US-008/AC-15")
    @DisplayName("US-008/AC-15 The comparison is skipped when dateOfBirth is invalid: only INVALID_FORMAT is reported")
    @EnumSource(Op.class)
    void shouldSkipComparisonWhenBirthIsInvalid(Op op) throws Exception {
        assertRejected(op, PersonBody.of("Ada", "Lovelace", "2000-13-01", "1999-01-01"),
                "dateOfBirth:INVALID_FORMAT");
    }

    @ParameterizedTest
    @Tag("US-008/AC-15")
    @DisplayName("US-008/AC-15 The comparison is skipped when dateOfBirth is missing: only REQUIRED is reported")
    @EnumSource(Op.class)
    void shouldSkipComparisonWhenBirthIsMissing(Op op) throws Exception {
        assertRejected(op, PersonBody.valid().omit("dateOfBirth"), "dateOfBirth:REQUIRED");
    }

    // ---- AC-16: several errors, order, one entry per field, codes only ----

    @ParameterizedTest
    @Tag("US-008/AC-16")
    @DisplayName("US-008/AC-16 All four invalid fields are reported once each, in fixed field order, whatever the body order")
    @EnumSource(Op.class)
    void shouldReportEveryInvalidFieldInFixedOrderRegardlessOfBodyOrder(Op op) throws Exception {
        PersonBody reversed = PersonBody.empty()
                .str("dateOfDeath", "bad-death")
                .str("dateOfBirth", "2020-13-40")
                .str("surname", "s".repeat(51))
                .str("name", " ");

        assertRejected(op, reversed,
                "name:REQUIRED", "surname:TOO_LONG", "dateOfBirth:INVALID_FORMAT", "dateOfDeath:INVALID_FORMAT");
    }

    @ParameterizedTest
    @Tag("US-008/AC-16")
    @DisplayName("US-008/AC-16 Contract example: REQUIRED, TOO_LONG and DATE_OF_BIRTH_AFTER_DATE_OF_DEATH together")
    @EnumSource(Op.class)
    void shouldReportRequiredTooLongAndBirthAfterDeathTogether(Op op) throws Exception {
        PersonBody body = PersonBody.of(null, "s".repeat(51), "2000-01-02", "2000-01-01");

        assertRejected(op, body, "name:REQUIRED", "surname:TOO_LONG", "dateOfBirth:DATE_OF_BIRTH_AFTER_DATE_OF_DEATH");
    }

    @ParameterizedTest
    @Tag("US-008/AC-16")
    @DisplayName("US-008/AC-16 name before surname even when only name and surname are invalid and sent in reverse")
    @EnumSource(Op.class)
    void shouldOrderNameBeforeSurname(Op op) throws Exception {
        PersonBody body = PersonBody.empty()
                .str("surname", "s".repeat(51))
                .str("name", "n".repeat(51))
                .str("dateOfBirth", "1815-12-10");

        assertRejected(op, body, "name:TOO_LONG", "surname:TOO_LONG");
    }

    @ParameterizedTest
    @Tag("US-008/AC-16")
    @DisplayName("US-008/AC-16 A birth date failing several checks yields one entry; the first failing check wins")
    @EnumSource(Op.class)
    void shouldReportOnlyTheFirstFailingCheckPerField(Op op) throws Exception {
        PersonBody body = PersonBody.of("Ada", "Lovelace", "2026-12-05", "2026-12-04");

        assertRejected(op, body, "dateOfBirth:DATE_OF_BIRTH_NOT_BEFORE_TODAY");
    }

    @ParameterizedTest
    @Tag("US-008/AC-16")
    @DisplayName("US-008/AC-16 The error body carries codes only: code and fieldErrors with field and code")
    @EnumSource(Op.class)
    void shouldReturnCodesOnlyInTheErrorBody(Op op) throws Exception {
        seed(op);

        ResultActions result = expectJson(send(op, PersonBody.valid().str("name", "").json()), 400);
        Map<String, Object> error = asMap(result);

        assertThat(error).containsOnlyKeys("code", "fieldErrors");
        result.andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    // ---- AC-18: malformed requests ----

    @ParameterizedTest(name = "US-008/AC-18 {0}: unreadable body {1} is MALFORMED_REQUEST")
    @Tag("US-008/AC-18")
    @MethodSource("unreadableBodies")
    void shouldRejectUnreadableJson(Op op, String json) throws Exception {
        assertMalformed(op, json);
    }

    static Stream<Arguments> unreadableBodies() {
        return forEachOp(new Object[] {"{not json"}, new Object[] {"{\"name\":\"Ada\""}, new Object[] {"not json at all"});
    }

    @ParameterizedTest(name = "US-008/AC-18 {0}: {1} = {2} is MALFORMED_REQUEST")
    @Tag("US-008/AC-18")
    @MethodSource("wrongTypeCases")
    void shouldRejectWrongJsonTypeForAnyField(Op op, String field, String rawJson) throws Exception {
        seed(op);
        String before = snapshot();

        expectError(send(op, PersonBody.valid().raw(field, rawJson).json()), 400, "MALFORMED_REQUEST");

        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest
    @Tag("US-008/AC-18")
    @DisplayName("US-008/AC-18 A wrong JSON type wins over field errors: MALFORMED_REQUEST without fieldErrors")
    @EnumSource(Op.class)
    void shouldReportMalformedRatherThanFieldErrorsWhenATypeIsWrong(Op op) throws Exception {
        assertMalformed(op, PersonBody.valid().raw("name", "123").str("surname", "").json());
    }
}
