package com.example.backend.people.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.contracts.people.ErrorField;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Unit tests of the lenient request reading rules; no Spring context. */
class PersonInputParserTest {

    private final JsonMapper json = new JsonMapper();

    private ParsedPersonInput parse(String body) {
        return PersonInputParser.parse(json.readTree(body));
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldReadAValidBodyAndIgnoreUnknownPropertiesIncludingId() {
        ParsedPersonInput parsed = parse(
            "{\"id\":5,\"extra\":1,\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}");

        assertThat(parsed.input().getName()).isEqualTo("Ada");
        assertThat(parsed.input().getSurname()).isEqualTo("Lovelace");
        assertThat(parsed.input().getDateOfBirth()).isEqualTo(LocalDate.of(1815, 12, 10));
        assertThat(parsed.input().getDateOfDeath()).isNull();
        assertThat(parsed.invalidFormatFields()).isEmpty();
    }

    @Test
    @Tag("US-008/AC-11")
    void shouldAcceptMissingAndNullValuesForLaterRequiredChecks() {
        ParsedPersonInput parsed = parse("{\"name\":null,\"dateOfBirth\":null,\"dateOfDeath\":null}");

        assertThat(parsed.input().getName()).isNull();
        assertThat(parsed.input().getSurname()).isNull();
        assertThat(parsed.input().getDateOfBirth()).isNull();
        assertThat(parsed.invalidFormatFields()).isEmpty();
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldRecordInvalidFormatForDateStringsThatAreNotCalendarDates() {
        ParsedPersonInput parsed = parse(
            "{\"name\":\"A\",\"surname\":\"B\",\"dateOfBirth\":\"2020-13-40\",\"dateOfDeath\":\"10/05/2020\"}");

        assertThat(parsed.invalidFormatFields()).containsExactlyInAnyOrder(ErrorField.DATE_OF_BIRTH, ErrorField.DATE_OF_DEATH);
        assertThat(parsed.input().getDateOfBirth()).isNull();
    }

    @Test
    @Tag("US-008/AC-18")
    void shouldRejectWrongJsonTypesAndNonObjectBodiesAsMalformed() {
        assertThatThrownBy(() -> parse("{\"name\":1}")).isInstanceOf(MalformedRequestException.class);
        assertThatThrownBy(() -> parse("{\"dateOfBirth\":20200101}")).isInstanceOf(MalformedRequestException.class);
        assertThatThrownBy(() -> parse("{\"dateOfDeath\":true}")).isInstanceOf(MalformedRequestException.class);
        assertThatThrownBy(() -> parse("[]")).isInstanceOf(MalformedRequestException.class);
        assertThatThrownBy(() -> PersonInputParser.parse(null)).isInstanceOf(MalformedRequestException.class);
    }

    @Test
    @Tag("US-008/AC-19")
    void shouldParseOnlyDecimalInt64PathIds() {
        assertThat(PeopleController.parseId("42")).isEqualTo(42L);
        assertThat(PeopleController.parseId("-1")).isEqualTo(-1L);
        assertThat(PeopleController.parseId("9223372036854775807")).isEqualTo(Long.MAX_VALUE);
        for (String bad : new String[] {"abc", "1.5", "9223372036854775808", "0x10", "+1", "", " 1"}) {
            assertThatThrownBy(() -> PeopleController.parseId(bad)).as(bad).isInstanceOf(MalformedRequestException.class);
        }
    }
}
