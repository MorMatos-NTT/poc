package com.example.backend.people.config;

import com.example.contracts.people.Error;
import com.example.contracts.people.FieldError;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.boot.jackson.JacksonMixin;

/** {@code fieldErrors} is present only with {@code VALIDATION_FAILED}; the generated DTO defaults it to an empty list, so omit empty/null. */
@JacksonMixin(Error.class)
public abstract class ErrorJsonMixin {

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public abstract List<FieldError> getFieldErrors();
}
