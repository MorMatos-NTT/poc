package com.example.backend.people.domain;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.FieldError;
import com.example.contracts.people.FieldErrorCode;
import com.example.contracts.people.PersonInput;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Field rules of US-008 (AC-11 to AC-16). One error per field at most; fixed field order
 * name, surname, dateOfBirth, dateOfDeath. "Today" comes from the injectable clock (UTC).
 */
@Component
public class PersonValidator {

    static final int MAX_TEXT_CODE_POINTS = 50;
    private static final Pattern ISO_DATE_SHAPE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private final Clock clock;

    PersonValidator(Clock clock) {
        this.clock = clock;
    }

    /** Returns the validated input or throws {@link ValidationFailedException}. */
    public PersonInput validate(PersonDraft draft) {
        List<FieldError> errors = new ArrayList<>();

        checkText(ErrorField.NAME, draft.name(), errors);
        checkText(ErrorField.SURNAME, draft.surname(), errors);

        LocalDate birth = null;
        boolean birthPresent = draft.dateOfBirth() != null;
        boolean birthValid = false;
        if (!birthPresent) {
            errors.add(error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.REQUIRED));
        } else {
            birth = parseDate(draft.dateOfBirth());
            birthValid = birth != null;
            if (!birthValid) {
                errors.add(error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.INVALID_FORMAT));
            }
        }

        LocalDate death = null;
        boolean deathValid = true;
        if (draft.dateOfDeath() != null) {
            death = parseDate(draft.dateOfDeath());
            deathValid = death != null;
        }

        // Birth: the first failing check wins; the cross-field check runs only when both dates are valid.
        if (birthValid) {
            if (!birth.isBefore(LocalDate.now(clock))) {
                errors.add(error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_NOT_BEFORE_TODAY));
            } else if (deathValid && death != null && birth.isAfter(death)) {
                errors.add(error(ErrorField.DATE_OF_BIRTH, FieldErrorCode.DATE_OF_BIRTH_AFTER_DATE_OF_DEATH));
            }
        }
        if (!deathValid) {
            errors.add(error(ErrorField.DATE_OF_DEATH, FieldErrorCode.INVALID_FORMAT));
        }

        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }
        return new PersonInput(draft.name(), draft.surname(), birth).dateOfDeath(death);
    }

    private static void checkText(ErrorField field, String value, List<FieldError> errors) {
        if (value == null || value.isBlank()) {
            errors.add(error(field, FieldErrorCode.REQUIRED));
        } else if (value.codePointCount(0, value.length()) > MAX_TEXT_CODE_POINTS) {
            errors.add(error(field, FieldErrorCode.TOO_LONG));
        }
    }

    /** Strict ISO-8601 calendar date (yyyy-MM-dd, no time part); {@code null} when invalid. */
    static LocalDate parseDate(String text) {
        if (!ISO_DATE_SHAPE.matcher(text).matches()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static FieldError error(ErrorField field, FieldErrorCode code) {
        return new FieldError(field, code);
    }
}
