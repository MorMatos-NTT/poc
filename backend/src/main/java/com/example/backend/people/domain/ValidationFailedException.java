package com.example.backend.people.domain;

import com.example.contracts.people.FieldError;
import java.util.List;

/** The body is well-formed but violates field rules. Carries at most one entry per field, in the fixed field order. */
public class ValidationFailedException extends RuntimeException {

    private final List<FieldError> fieldErrors;

    public ValidationFailedException(List<FieldError> fieldErrors) {
        super("Validation failed: " + fieldErrors.size() + " field error(s)");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<FieldError> fieldErrors() {
        return fieldErrors;
    }
}
