package com.example.backend.people.web;

import com.example.contracts.people.Error;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.boot.jackson.JacksonMixin;

/**
 * The contract says {@code fieldErrors} is present only with {@code VALIDATION_FAILED}. The generated DTO initialises
 * it to an empty list, so empty and {@code null} values are omitted for {@link Error}. Other contract DTOs keep their
 * nulls: {@code Person.dateOfDeath} is always present.
 */
@JacksonMixin(Error.class)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
abstract class ErrorMixin {
}
