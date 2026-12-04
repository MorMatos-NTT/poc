package com.example.backend.people.domain;

/**
 * A create/update body after JSON type checks, before field validation. Every value is {@code null} when the
 * property was absent or JSON {@code null}. Dates are still text so that {@code INVALID_FORMAT} can be reported.
 */
public record PersonDraft(String name, String surname, String dateOfBirth, String dateOfDeath) {}
