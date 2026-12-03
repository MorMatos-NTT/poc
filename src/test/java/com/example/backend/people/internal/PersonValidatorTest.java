package com.example.backend.people.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.FieldError;
import com.example.contracts.people.FieldErrorCode;
import com.example.contracts.people.PersonInput;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Unit tests of the field rules; no Spring context. */
class PersonValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 3);

    private static PersonInput valid() {
        return new PersonInput("Ada", "Lovelace", LocalDate.of(1815, 12, 10)).dateOfDeath(LocalDate.of(1852, 11, 27));
    }

    private static List<FieldError> validate(PersonInput input, ErrorField... invalidFormat) {
        Set<ErrorField> set = invalidFormat.length == 0 ? EnumSet.noneOf(ErrorField.class) : EnumSet.copyOf(List.of(invalidFormat));
        return PersonValidator.validate(input, set, TODAY);
    }

    private static FieldError error(ErrorField field, FieldErrorCode code) {
        return new FieldError(field, code);
    }

    @Test
    @Tag("US-008/AC-07")
    void shouldAcceptAValidPerson() {
        assertThat(validate(valid())).isEmpty();
    }

    @Test
    @Tag("US-008/AC-11")
    void shouldReportRequiredForNullAndBlankNameAndSurname() {
        assertThat(validate(valid().name(null).surname(" \t"))).containsExactly(
            error(ErrorField.NAME, FieldErrorCode.REQUIRED), error(ErrorField.SURNAME, FieldErrorCode.REQUIRED));
    }

    @Test
    @Tag("US-008/AC-12")
    void shouldCountTextLengthInCodePoints() {
        String fiftyEmoji = "\uD83D\uDE00".repeat(50);
        assertThat(validate(valid().name(fiftyEmoji))).isEmpty();
        assertThat(validate(valid().name(fiftyEmoji + "a"))).containsExactly(
            error(ErrorField.NAME, FieldErrorCode.TOO_LONG));
    }

    @Test
    @Tag("US-008/AC-13")
    void shouldReportRequiredForMissingBirthAndInvalidFormatWhenTheStringWasNotADate() {
        assertThat(validate(valid().dateOfBirth(null))).containsExactly(
            error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.REQUIRED));
        assertThat(validate(valid().dateOfBirth(null).dateOfDeath(null), ErrorField.DATE_OF_BIRTH, ErrorField.DATE_OF_DEATH))
            .containsExactly(error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.INVALID_FORMAT),
                error(ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT));
    }

    @Test
    @Tag("US-008/AC-14")
    void shouldRejectBirthTodayAndLaterButAcceptYesterday() {
        assertThat(validate(valid().dateOfBirth(TODAY).dateOfDeath(null))).containsExactly(
            error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY));
        assertThat(validate(valid().dateOfBirth(TODAY.plusDays(1)).dateOfDeath(null))).hasSize(1);
        assertThat(validate(valid().dateOfBirth(TODAY.minusDays(1)).dateOfDeath(null))).isEmpty();
    }

    @Test
    @Tag("US-008/AC-15")
    void shouldRejectBirthAfterDeathAcceptEqualAndSkipWhenDeathIsNullOrInvalid() {
        LocalDate day = LocalDate.of(1900, 1, 2);
        assertThat(validate(valid().dateOfBirth(day).dateOfDeath(day.minusDays(1)))).containsExactly(
            error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_AFTER_DATE_OF_DEATH));
        assertThat(validate(valid().dateOfBirth(day).dateOfDeath(day))).isEmpty();
        assertThat(validate(valid().dateOfBirth(day).dateOfDeath(null))).isEmpty();
        assertThat(validate(valid().dateOfBirth(day).dateOfDeath(null), ErrorField.DATE_OF_DEATH)).containsExactly(
            error(ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT));
    }

    @Test
    @Tag("US-008/AC-15")
    @Tag("US-008/AC-16")
    void shouldApplyPerFieldPrecedenceAndFixedFieldOrder() {
        // birth today and after death: NOT_BEFORE_TODAY wins; surname problems come before birth problems.
        PersonInput input = valid().name("").surname("s".repeat(51)).dateOfBirth(TODAY).dateOfDeath(LocalDate.of(1900, 1, 1));

        assertThat(validate(input)).containsExactly(
            error(ErrorField.NAME, FieldErrorCode.REQUIRED),
            error(ErrorField.SURNAME, FieldErrorCode.TOO_LONG),
            error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY));
    }
}
