package com.example.backend.people.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.FieldError;
import com.example.contracts.people.FieldErrorCode;
import com.example.contracts.people.PersonInput;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Unit tests of the field rules; no Spring context. "Today" is 2026-12-04 UTC. */
class PersonValidatorTest {

    private final PersonValidator validator =
            new PersonValidator(Clock.fixed(Instant.parse("2026-12-04T00:00:00Z"), ZoneOffset.UTC));

    private List<FieldError> errorsOf(PersonDraft draft) {
        return catchThrowableOfType(ValidationFailedException.class, () -> validator.validate(draft)).fieldErrors();
    }

    private static FieldError e(ErrorField field, FieldErrorCode code) {
        return new FieldError(field, code);
    }

    @Test
    @Tag("US-008/AC-07")
    @Tag("US-008/AC-08")
    void shouldBuildInputWithNullDateOfDeathWhenAbsent() {
        PersonInput input = validator.validate(new PersonDraft("Ada", "Lovelace", "1815-12-10", null));

        assertThat(input.getDateOfBirth()).isEqualTo(LocalDate.of(1815, 12, 10));
        assertThat(input.getDateOfDeath()).isNull();
    }

    @Test
    @Tag("US-008/AC-11")
    void shouldTreatNullAndBlankTextAsRequired() {
        assertThat(errorsOf(new PersonDraft(null, " \t", "1815-12-10", null)))
                .containsExactly(e(ErrorField.NAME, FieldErrorCode.REQUIRED), e(ErrorField.SURNAME, FieldErrorCode.REQUIRED));
    }

    @Test
    @Tag("US-008/AC-12")
    void shouldCountCodePointsForTheLengthLimit() {
        String emoji50 = "\uD83D\uDE00".repeat(50);
        String emoji51 = "\uD83D\uDE00".repeat(51);

        assertThat(validator.validate(new PersonDraft(emoji50, emoji50, "1815-12-10", null)).getName())
                .isEqualTo(emoji50);
        assertThat(errorsOf(new PersonDraft(emoji51, "x", "1815-12-10", null)))
                .containsExactly(e(ErrorField.NAME, FieldErrorCode.TOO_LONG));
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldDistinguishRequiredFromInvalidFormat() {
        assertThat(errorsOf(new PersonDraft("a", "b", null, "2020-13-40")))
                .containsExactly(
                        e(ErrorField.DATE_OF_BIRTH, FieldErrorCode.REQUIRED),
                        e(ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT));
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldAcceptOnlyStrictIsoCalendarDates() {
        assertThat(PersonValidator.parseDate("2020-02-29")).isEqualTo(LocalDate.of(2020, 2, 29));
        assertThat(PersonValidator.parseDate("2021-02-29")).isNull();
        assertThat(PersonValidator.parseDate("2020-05-10T10:00")).isNull();
        assertThat(PersonValidator.parseDate("10/05/2020")).isNull();
    }

    @Test
    @Tag("US-008/AC-14")
    void shouldRejectTodayAndAcceptYesterdayAsDateOfBirth() {
        assertThat(errorsOf(new PersonDraft("a", "b", "2026-12-04", null)))
                .containsExactly(e(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY));
        assertThat(validator.validate(new PersonDraft("a", "b", "2026-12-03", null)).getDateOfBirth())
                .isEqualTo(LocalDate.of(2026, 12, 3));
    }

    @Test
    @Tag("US-008/AC-15")
    void shouldCompareBirthWithDeathOnlyWhenBothAreValid() {
        assertThat(errorsOf(new PersonDraft("a", "b", "2000-01-02", "2000-01-01")))
                .containsExactly(e(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_AFTER_DATE_OF_DEATH));
        assertThat(validator.validate(new PersonDraft("a", "b", "2000-01-01", "2000-01-01")).getDateOfDeath())
                .isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(errorsOf(new PersonDraft("a", "b", "2000-01-02", "bad")))
                .containsExactly(e(ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT));
    }

    @Test
    @Tag("US-008/AC-16")
    void shouldReportAtMostOneErrorPerFieldInTheFixedOrder() {
        assertThat(errorsOf(new PersonDraft(null, "s".repeat(51), "2026-12-04", "2000-01-01")))
                .containsExactly(
                        e(ErrorField.NAME, FieldErrorCode.REQUIRED),
                        e(ErrorField.SURNAME, FieldErrorCode.TOO_LONG),
                        e(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY));
    }
}
