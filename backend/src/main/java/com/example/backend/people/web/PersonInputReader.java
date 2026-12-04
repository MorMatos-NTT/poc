package com.example.backend.people.web;

import com.example.backend.people.domain.MalformedRequestException;
import com.example.backend.people.domain.PersonDraft;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads a create/update body. Enforces only the JSON-level rules: unreadable JSON, a non-object body, or a wrong
 * JSON type for any known field is {@code MALFORMED_REQUEST} (US-008 AC-18). Field rules are applied later by the
 * domain. Unknown properties, including {@code id}, are ignored.
 */
@Component
class PersonInputReader {

    private static final Set<String> TEXT_FIELDS = Set.of("name", "surname", "dateOfBirth", "dateOfDeath");

    private final JsonMapper mapper;

    PersonInputReader(JsonMapper mapper) {
        this.mapper = mapper;
    }

    PersonDraft read(byte[] body) {
        JsonNode root;
        try {
            root = body == null || body.length == 0
                    ? null
                    : mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
        } catch (JacksonException e) {
            throw new MalformedRequestException("Body is not readable JSON");
        }
        if (root == null || !root.isObject()) {
            throw new MalformedRequestException("Body is not a JSON object");
        }
        for (String field : TEXT_FIELDS) {
            JsonNode value = root.get(field);
            if (value != null && !value.isNull() && !value.isString()) {
                throw new MalformedRequestException("Field " + field + " must be a JSON string");
            }
        }
        return new PersonDraft(text(root, "name"), text(root, "surname"), text(root, "dateOfBirth"),
                text(root, "dateOfDeath"));
    }

    private static String text(JsonNode root, String field) {
        JsonNode value = root.get(field);
        return value == null || value.isNull() ? null : value.stringValue();
    }
}
