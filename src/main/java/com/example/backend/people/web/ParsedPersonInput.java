package com.example.backend.people.web;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.PersonInput;
import java.util.Set;

/**
 * A request body read into the contract DTO. Date strings that are not ISO-8601 calendar dates leave the DTO value
 * {@code null} and are listed in {@code invalidFormatFields} so that they are reported as {@code INVALID_FORMAT}.
 */
record ParsedPersonInput(PersonInput input, Set<ErrorField> invalidFormatFields) {
}
