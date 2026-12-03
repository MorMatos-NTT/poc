package com.example.backend.people;

import com.example.contracts.people.FieldError;
import java.util.List;

/** Raised when a person payload breaks the field rules (error code {@code VALIDATION_FAILED}). */
public class PersonValidationException extends RuntimeException {

    private final transient List<FieldError> fieldErrors;

    public PersonValidationException(List<FieldError> fieldErrors) {
        super("Person validation failed");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    /** At most one entry per field, in the fixed order name, surname, dateOfBirth, dateOfDeath. */
    public List<FieldError> getFieldErrors() {
        return fieldErrors;
    }
}
