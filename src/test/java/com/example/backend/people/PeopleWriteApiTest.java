package com.example.backend.people;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** US-008 write side: {@code POST /people} and {@code PUT /people/{id}} (operations createPerson, updatePerson). */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class PeopleWriteApiTest extends PeopleApiTestSupport {

    private static final String TODAY = FixedClockConfig.TODAY_UTC; // 2026-12-03
    private static final String YESTERDAY = "2026-12-02";

    /** Write operation under test; for {@code PUT} an existing person is created first and then replaced. */
    enum Op {
        POST, PUT
    }

    /** Sends {@code json} with the given operation as an administrator. */
    private ResultActions submit(Op op, String json) throws Exception {
        return submit(op, ADMIN, json);
    }

    private ResultActions submit(Op op, org.springframework.test.web.servlet.request.RequestPostProcessor session,
        String json) throws Exception {
        if (op == Op.POST) {
            return create(session, json);
        }
        long id = createAsAdmin(person("Existing", "Person", "1970-01-01", null));
        return update(session, String.valueOf(id), json);
    }

    /** Builds a JSON object from raw JSON fragments; a {@code null} fragment omits the property. */
    private static String json(String name, String surname, String dateOfBirth, String dateOfDeath) {
        StringBuilder sb = new StringBuilder("{");
        append(sb, "name", name);
        append(sb, "surname", surname);
        append(sb, "dateOfBirth", dateOfBirth);
        append(sb, "dateOfDeath", dateOfDeath);
        return sb.append('}').toString();
    }

    private static void append(StringBuilder sb, String property, String rawValue) {
        if (rawValue == null) {
            return;
        }
        if (sb.length() > 1) {
            sb.append(',');
        }
        sb.append('"').append(property).append("\":").append(rawValue);
    }

    private static String q(String text) {
        return "\"" + text + "\"";
    }

    private int count() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM person", Integer.class);
    }

    private String snapshot() {
        return jdbc.queryForList("SELECT id, name, surname, date_of_birth, date_of_death FROM person ORDER BY id")
            .toString();
    }

    private void assertOneFieldError(ResultActions result, String field, String code) throws Exception {
        result
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
            .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
            .andExpect(jsonPath("$.fieldErrors[0].code").value(code));
    }

    // ---- 401 / 403 -------------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-04")
    void shouldReturn401UnauthenticatedOnWritesWithoutSessionAndChangeNothing() throws Exception {
        long id = createAsAdmin(validPerson());
        String before = snapshot();

        create(null, validPerson())
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        update(null, String.valueOf(id), person("Other", "Name", "1990-01-01", null))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        Assertions.assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-06")
    void shouldReturn403ForbiddenForRegisteredOnPostAndPutEvenWithValidBodyAndChangeNothing() throws Exception {
        long id = createAsAdmin(validPerson());
        String before = snapshot();

        create(REGISTERED, validPerson())
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        update(REGISTERED, String.valueOf(id), person("Other", "Name", "1990-01-01", null))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        create(OTHER_ROLE, validPerson()).andExpect(status().isForbidden());
        update(OTHER_ROLE, String.valueOf(id), validPerson()).andExpect(status().isForbidden());

        Assertions.assertThat(snapshot()).isEqualTo(before);
    }

    // ---- POST success --------------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-07")
    void shouldCreatePersonWithLocationHeaderAndServerGeneratedId() throws Exception {
        MvcResult created = create(ADMIN, person("Ada", "Lovelace", "1815-12-10", "1852-11-27"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$", aMapWithSize(5)))
            .andExpect(jsonPath("$.name").value("Ada"))
            .andExpect(jsonPath("$.surname").value("Lovelace"))
            .andExpect(jsonPath("$.dateOfBirth").value("1815-12-10"))
            .andExpect(jsonPath("$.dateOfDeath").value("1852-11-27"))
            .andReturn();
        String response = created.getResponse().getContentAsString();

        long id = new tools.jackson.databind.json.JsonMapper().readTree(response).get("id").asLong();
        Assertions.assertThat(id).isPositive();
        Assertions.assertThat(created.getResponse().getHeader("Location")).isEqualTo("/people/" + id);

        String viaGet = read(REGISTERED, String.valueOf(id)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString();
        Assertions.assertThat(viaGet).isEqualTo(response);
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldIgnoreAClientSuppliedIdOnCreate() throws Exception {
        create(ADMIN, "{\"id\":999999,\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\","
            + "\"unknown\":true}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.not(999999)))
            .andExpect(jsonPath("$", aMapWithSize(5)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"omitted", "null"})
    @Tag("US-008/AC-08")
    void shouldCreatePersonWithNullDateOfDeathWhenOmittedOrNull(String variant) throws Exception {
        String body = json(q("Grace"), q("Murray"), q("1980-05-17"), variant.equals("null") ? "null" : null);

        String response = create(ADMIN, body)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dateOfDeath").value(is((Object) null)))
            .andReturn().getResponse().getContentAsString();
        long id = new tools.jackson.databind.json.JsonMapper().readTree(response).get("id").asLong();

        read(REGISTERED, String.valueOf(id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dateOfDeath").value(is((Object) null)));
    }

    @Test
    @Tag("US-008/AC-17")
    void shouldAllowDuplicatePeopleWithDifferentIds() throws Exception {
        createAsAdmin(validPerson());

        long first = createAsAdmin(validPerson());
        long second = createAsAdmin(validPerson());

        Assertions.assertThat(first).isNotEqualTo(second);
        Assertions.assertThat(count()).isEqualTo(3);
    }

    // ---- PUT success / 404 ---------------------------------------------------------------------------------

    @Test
    @Tag("US-008/AC-09")
    void shouldReplaceAnExistingPersonKeepingItsId() throws Exception {
        long id = createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));

        String response = update(ADMIN, String.valueOf(id), person("Ada", "King", "1815-12-11", "1852-11-28"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.surname").value("King"))
            .andExpect(jsonPath("$.dateOfBirth").value("1815-12-11"))
            .andExpect(jsonPath("$.dateOfDeath").value("1852-11-28"))
            .andReturn().getResponse().getContentAsString();

        String viaGet = read(REGISTERED, String.valueOf(id)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString();
        Assertions.assertThat(viaGet).isEqualTo(response);
        Assertions.assertThat(count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"omitted", "null"})
    @Tag("US-008/AC-09")
    void shouldClearDateOfDeathWhenOmittedOrNullOnUpdate(String variant) throws Exception {
        long id = createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));

        update(ADMIN, String.valueOf(id), json(q("Ada"), q("Lovelace"), q("1815-12-10"),
            variant.equals("null") ? "null" : null))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dateOfDeath").value(is((Object) null)));

        read(REGISTERED, String.valueOf(id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dateOfDeath").value(is((Object) null)));
    }

    @Test
    @Tag("US-008/AC-10")
    void shouldReturn404PersonNotFoundOnUpdateOfUnknownIdAndCreateNothing() throws Exception {
        createAsAdmin(validPerson());
        String before = snapshot();

        update(ADMIN, "987654321", validPerson())
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        Assertions.assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    @Tag("US-008/AC-10")
    @Tag("US-008/AC-11")
    void shouldReportValidationFailureBeforeNotFoundOnUpdateOfUnknownId() throws Exception {
        update(ADMIN, "987654321", json(q(""), q("Lovelace"), q("1815-12-10"), null))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ---- 400 VALIDATION_FAILED -----------------------------------------------------------------------------

    static Stream<Arguments> missingNullOrBlankText() {
        return Stream.of("name", "surname").flatMap(field -> Stream.of(
            Arguments.of(field, null),        // missing
            Arguments.of(field, "null"),
            Arguments.of(field, "\"\""),
            Arguments.of(field, "\"   \""),
            Arguments.of(field, "\"\\t\\n\"")));
    }

    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("missingNullOrBlankText")
    @Tag("US-008/AC-11")
    void shouldRejectMissingNullOrBlankNameAndSurnameWithRequired(String field, String raw) throws Exception {
        for (Op op : Op.values()) {
            String name = field.equals("name") ? raw : q("Ada");
            String surname = field.equals("surname") ? raw : q("Lovelace");
            int before = count();

            assertOneFieldError(submit(op, json(name, surname, q("1815-12-10"), null)), field, "REQUIRED");

            Assertions.assertThat(count()).isEqualTo(before + (op == Op.PUT ? 1 : 0)); // PUT seeds one person
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "surname"})
    @Tag("US-008/AC-12")
    void shouldRejectMoreThan50CodePointsWithTooLong(String field) throws Exception {
        String tooLong = "a".repeat(51);
        String tooLongSupplementary = "\uD83D\uDE00".repeat(51); // 51 code points, 102 UTF-16 units
        for (Op op : Op.values()) {
            for (String text : new String[] {tooLong, tooLongSupplementary}) {
                String name = field.equals("name") ? q(text) : q("Ada");
                String surname = field.equals("surname") ? q(text) : q("Lovelace");
                assertOneFieldError(submit(op, json(name, surname, q("1815-12-10"), null)), field, "TOO_LONG");
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "surname"})
    @Tag("US-008/AC-12")
    void shouldAcceptExactly50CodePointsCountedAsCodePointsNotUtf16UnitsOrBytes(String field) throws Exception {
        // 50 emoji = 50 code points = 100 UTF-16 units = 200 bytes; 50 'e-acute' = 100 bytes.
        for (String text : new String[] {"a".repeat(50), "\uD83D\uDE00".repeat(50), "\u00E9".repeat(50)}) {
            String name = field.equals("name") ? q(text) : q("Ada");
            String surname = field.equals("surname") ? q(text) : q("Lovelace");

            create(ADMIN, json(name, surname, q("1815-12-10"), null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$." + field).value(text));
            long id = createAsAdmin(json(name, surname, q("1815-12-10"), null));
            update(ADMIN, String.valueOf(id), json(name, surname, q("1815-12-10"), null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$." + field).value(text));
        }
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-13")
    void shouldRejectMissingOrNullDateOfBirthWithRequired(Op op) throws Exception {
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), null, null)), "dateOfBirth", "REQUIRED");
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), "null", null)), "dateOfBirth", "REQUIRED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2020-13-40", "2020-02-30", "10/05/2020", "2020-01-01T10:00:00", "2020-01-01T10:00:00Z",
        "2020-1-1", "20200101", "", " ", "not a date", "+12345-01-01", "2020-01-01 "})
    @Tag("US-008/AC-13")
    void shouldRejectDatesThatAreNotIsoCalendarDatesWithInvalidFormat(String value) throws Exception {
        for (Op op : Op.values()) {
            assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q(value), null)), "dateOfBirth", "INVALID_FORMAT");
            assertOneFieldError(
                submit(op, json(q("Ada"), q("Lovelace"), q("1815-12-10"), q(value))), "dateOfDeath", "INVALID_FORMAT");
        }
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-14")
    void shouldRejectDateOfBirthTodayUtcOrLaterAndAcceptYesterday(Op op) throws Exception {
        // The test clock is 2026-12-03T23:30Z in a zone where it is already 2026-12-04: today is the UTC date.
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q(TODAY), null)),
            "dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY");
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q("2026-12-04"), null)),
            "dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY");
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q("2999-01-01"), null)),
            "dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY");

        submit(op, json(q("Ada"), q("Lovelace"), q(YESTERDAY), null))
            .andExpect(status().is(op == Op.POST ? 201 : 200))
            .andExpect(jsonPath("$.dateOfBirth").value(YESTERDAY));
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-15")
    void shouldRejectBirthAfterDeathAndAcceptEqualDates(Op op) throws Exception {
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q("1900-01-02"), q("1900-01-01"))),
            "dateOfBirth", "DATE_OF_BIRTH_AFTER_DATE_OF_DEATH");

        submit(op, json(q("Ada"), q("Lovelace"), q("1900-01-01"), q("1900-01-01")))
            .andExpect(status().is(op == Op.POST ? 201 : 200));
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-15")
    void shouldSkipTheBirthVersusDeathComparisonWhenDeathIsAbsentOrAnyDateIsInvalid(Op op) throws Exception {
        submit(op, json(q("Ada"), q("Lovelace"), q("1900-01-02"), null)).andExpect(status().is(op == Op.POST ? 201 : 200));
        submit(op, json(q("Ada"), q("Lovelace"), q("1900-01-02"), "null")).andExpect(status().is(op == Op.POST ? 201 : 200));

        // Invalid death date: only the death date is reported, not the birth date.
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q("1900-01-02"), q("1900-13-01"))),
            "dateOfDeath", "INVALID_FORMAT");
        // Invalid birth date: only the birth date is reported.
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q("1900-13-01"), q("1900-01-01"))),
            "dateOfBirth", "INVALID_FORMAT");
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-15")
    @Tag("US-008/AC-16")
    void shouldReportOnlyTheFirstFailingCheckPerField(Op op) throws Exception {
        // Birth today AND after death: NOT_BEFORE_TODAY wins over AFTER_DATE_OF_DEATH.
        assertOneFieldError(submit(op, json(q("Ada"), q("Lovelace"), q(TODAY), q("1900-01-01"))),
            "dateOfBirth", "DATE_OF_BIRTH_NOT_BEFORE_TODAY");
        // Blank name beats any length check: one REQUIRED entry.
        assertOneFieldError(submit(op, json(q(" ".repeat(60)), q("Lovelace"), q("1815-12-10"), null)), "name", "REQUIRED");
    }

    @ParameterizedTest
    @EnumSource(Op.class)
    @Tag("US-008/AC-16")
    void shouldListEveryInvalidFieldOnceInFixedOrderRegardlessOfBodyOrder(Op op) throws Exception {
        // Properties deliberately in reverse order.
        String body = "{\"dateOfDeath\":\"1900-99-99\",\"dateOfBirth\":null,\"surname\":\"" + "s".repeat(51)
            + "\",\"name\":\"  \"}";

        submit(op, body)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$", aMapWithSize(2)))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.fieldErrors", hasSize(4)))
            .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("name", "surname", "dateOfBirth", "dateOfDeath")))
            .andExpect(jsonPath("$.fieldErrors[*].code")
                .value(contains("REQUIRED", "TOO_LONG", "REQUIRED", "INVALID_FORMAT")))
            .andExpect(jsonPath("$.fieldErrors[0]", aMapWithSize(2)));
    }

    @Test
    @Tag("US-008/AC-16")
    void shouldReportBirthAfterDeathTogetherWithOtherFieldErrorsInFixedOrder() throws Exception {
        create(ADMIN, json(q(""), q("x".repeat(51)), q("1900-01-02"), q("1900-01-01")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("name", "surname", "dateOfBirth")))
            .andExpect(jsonPath("$.fieldErrors[*].code")
                .value(contains("REQUIRED", "TOO_LONG", "DATE_OF_BIRTH_AFTER_DATE_OF_DEATH")));
    }

    @Test
    @Tag("US-008/AC-11")
    @Tag("US-008/AC-12")
    @Tag("US-008/AC-13")
    @Tag("US-008/AC-14")
    @Tag("US-008/AC-15")
    void shouldChangeNoDataWhenAWriteIsRejectedByValidation() throws Exception {
        long id = createAsAdmin(validPerson());
        String before = snapshot();

        create(ADMIN, json(q(""), q("Lovelace"), q("1815-12-10"), null)).andExpect(status().isBadRequest());
        update(ADMIN, String.valueOf(id), json(q("Ada"), q("x".repeat(51)), q("1815-12-10"), null))
            .andExpect(status().isBadRequest());
        update(ADMIN, String.valueOf(id), json(q("Ada"), q("Lovelace"), q(TODAY), null)).andExpect(status().isBadRequest());

        Assertions.assertThat(snapshot()).isEqualTo(before);
    }

    // ---- 400 MALFORMED_REQUEST -----------------------------------------------------------------------------

    static Stream<String> malformedBodies() {
        return Stream.of(
            "{not json",
            "",
            "null",
            "[]",
            "\"text\"",
            "42",
            "{\"name\":5,\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}",
            "{\"name\":true,\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}",
            "{\"name\":{},\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}",
            "{\"name\":[\"Ada\"],\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}",
            "{\"name\":\"Ada\",\"surname\":7,\"dateOfBirth\":\"1815-12-10\"}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":18151210}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":true}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":{}}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":[\"1815-12-10\"]}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\",\"dateOfDeath\":18521127}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\",\"dateOfDeath\":false}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\",\"dateOfDeath\":{\"a\":1}}",
            "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\",\"dateOfDeath\":[]}",
            // a wrong type wins over field errors elsewhere in the same body
            "{\"name\":5,\"surname\":\"\",\"dateOfBirth\":null}");
    }

    @ParameterizedTest
    @MethodSource("malformedBodies")
    @Tag("US-008/AC-18")
    void shouldReturn400MalformedRequestWithoutFieldErrorsForUnreadableOrWronglyTypedBodies(String body) throws Exception {
        for (Op op : Op.values()) {
            int before = count();

            submit(op, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

            Assertions.assertThat(count()).isEqualTo(before + (op == Op.PUT ? 1 : 0));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "9223372036854775808", "-9223372036854775809", "0x10", "+1"})
    @Tag("US-008/AC-19")
    void shouldReturn400MalformedRequestOnPutWhenIdIsNotAnInt64(String id) throws Exception {
        long existing = createAsAdmin(validPerson());
        String before = snapshot();

        update(ADMIN, id, validPerson())
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        // The id check runs before the body is validated.
        update(ADMIN, id, json(q(""), q(""), null, null))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        Assertions.assertThat(snapshot()).isEqualTo(before);
        Assertions.assertThat(existing).isPositive();
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldCheckAuthenticationAndAuthorizationBeforeThePathIdOnPut() throws Exception {
        update(null, "abc", validPerson()).andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        update(REGISTERED, "abc", validPerson()).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
