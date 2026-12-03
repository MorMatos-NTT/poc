package com.example.backend.people.web;

import com.example.contracts.people.ErrorField;
import com.example.contracts.people.PersonInput;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Reads a JSON request body into {@link PersonInput} with the contract's leniency rules:
 * <ul>
 *   <li>missing or {@code null} values are accepted here and reported later as {@code REQUIRED};</li>
 *   <li>a JSON value of the wrong type (number, boolean, object, array) for any field, or a body that is not a JSON
 *       object, is {@link MalformedRequestException};</li>
 *   <li>a JSON string that is not an ISO-8601 calendar date (yyyy-MM-dd) is recorded as {@code INVALID_FORMAT};</li>
 *   <li>unknown properties, including {@code id}, are ignored.</li>
 * </ul>
 */
final class PersonInputParser {

    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private PersonInputParser() {
    }

    static ParsedPersonInput parse(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new MalformedRequestException("Body must be a JSON object");
        }
        Set<ErrorField> invalidFormat = EnumSet.noneOf(ErrorField.class);
        PersonInput input = new PersonInput()
            .name(text(body, "name"))
            .surname(text(body, "surname"))
            .dateOfBirth(date(body, "dateOfBirth", ErrorField.DATE_OF_BIRTH, invalidFormat))
            .dateOfDeath(date(body, "dateOfDeath", ErrorField.DATE_OF_DEATH, invalidFormat));
        return new ParsedPersonInput(input, invalidFormat);
    }

    private static String text(JsonNode body, String property) {
        JsonNode node = body.get(property);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            throw new MalformedRequestException("Property " + property + " must be a string");
        }
        return node.asString();
    }

    private static LocalDate date(JsonNode body, String property, ErrorField field, Set<ErrorField> invalidFormat) {
        JsonNode node = body.get(property);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            throw new MalformedRequestException("Property " + property + " must be a string");
        }
        String value = node.asString();
        if (ISO_DATE.matcher(value).matches()) {
            try {
                return LocalDate.parse(value);
            } catch (DateTimeException e) {
                // falls through: not a valid calendar date, for example 2020-13-40
            }
        }
        invalidFormat.add(field);
        return null;
    }
}
