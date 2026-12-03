package com.example.backend.people.internal;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.FieldError;
import com.example.contracts.people.FieldErrorCode;
import com.example.contracts.people.PersonInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Field rules of a person payload (US-008 AC-11 to AC-16). At most one error per field; entries come in the fixed
 * order name, surname, dateOfBirth, dateOfDeath. Per field the first failing check wins: REQUIRED or
 * INVALID_FORMAT, then TOO_LONG, then DATE_OF_BIRTH_NOT_BEFORE_TODAY, then DATE_OF_BIRTH_AFTER_DATE_OF_DEATH.
 */
public final class PersonValidator {

    public static final int MAX_TEXT_LENGTH = 50;

    private PersonValidator() {
    }

    /**
     * @param invalidFormatFields date fields whose JSON string was not an ISO-8601 calendar date; the matching
     *     value in {@code input} is {@code null} and must not be reported as {@code REQUIRED}
     * @param today the server date in UTC
     */
    public static List<FieldError> validate(PersonInput input, Set<ErrorField> invalidFormatFields, LocalDate today) {
        List<FieldError> errors = new ArrayList<>();
        addIfPresent(errors, ErrorField.NAME, validateText(input.getName()));
        addIfPresent(errors, ErrorField.SURNAME, validateText(input.getSurname()));
        addIfPresent(errors, ErrorField.DATE_OF_BIRTH, validateDateOfBirth(input, invalidFormatFields, today));
        if (invalidFormatFields.contains(ErrorField.DATE_OF_DEATH)) {
            addIfPresent(errors, ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT);
        }
        return errors;
    }

    private static FieldErrorCode validateText(String value) {
        if (value == null || value.isBlank()) {
            return FieldErrorCode.REQUIRED;
        }
        if (value.codePointCount(0, value.length()) > MAX_TEXT_LENGTH) {
            return FieldErrorCode.TOO_LONG;
        }
        return null;
    }

    private static FieldErrorCode validateDateOfBirth(
        PersonInput input, Set<ErrorField> invalidFormatFields, LocalDate today) {
        if (invalidFormatFields.contains(ErrorField.DATE_OF_BIRTH)) {
            return FieldErrorCode.INVALID_FORMAT;
        }
        LocalDate birth = input.getDateOfBirth();
        if (birth == null) {
            return FieldErrorCode.REQUIRED;
        }
        if (!birth.isBefore(today)) {
            return FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY;
        }
        LocalDate death = input.getDateOfDeath();
        boolean deathComparable = death != null && !invalidFormatFields.contains(ErrorField.DATE_OF_DEATH);
        if (deathComparable && birth.isAfter(death)) {
            return FieldErrorCode.DATE_OF_BIRTH_AFTER_DATE_OF_DEATH;
        }
        return null;
    }

    private static void addIfPresent(List<FieldError> errors, ErrorField field, FieldErrorCode code) {
        if (code != null) {
            errors.add(new FieldError(field, code));
        }
    }
}
