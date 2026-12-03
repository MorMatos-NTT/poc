package com.example.backend.people.web;

import com.example.backend.people.PeopleService;
import com.example.contracts.people.Person;
import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * HTTP adapter of the contract {@code openapi/people.yaml} (operations listPeople, getPerson, createPerson,
 * updatePerson). Roles are enforced before this class by {@link PeopleSecurityConfig}; here the id is checked
 * first, then the body, then existence (check order 401, 403, 400, 404).
 */
@RestController
class PeopleController {

    private static final Pattern INTEGER = Pattern.compile("-?\\d+");

    private final PeopleService service;

    PeopleController(PeopleService service) {
        this.service = service;
    }

    @GetMapping("/people")
    List<Person> listPeople() {
        return service.list();
    }

    @GetMapping("/people/{id}")
    Person getPerson(@PathVariable String id) {
        return service.get(parseId(id));
    }

    @PostMapping("/people")
    ResponseEntity<Person> createPerson(@RequestBody(required = false) JsonNode body) {
        ParsedPersonInput parsed = PersonInputParser.parse(body);
        Person created = service.create(parsed.input(), parsed.invalidFormatFields());
        return ResponseEntity.created(URI.create("/people/" + created.getId())).body(created);
    }

    @PutMapping("/people/{id}")
    Person updatePerson(@PathVariable String id, @RequestBody(required = false) JsonNode body) {
        long personId = parseId(id);
        ParsedPersonInput parsed = PersonInputParser.parse(body);
        return service.update(personId, parsed.input(), parsed.invalidFormatFields());
    }

    /** Decimal int64 only: {@code abc}, {@code 1.5}, {@code +1}, {@code 0x10} and overflows are malformed. */
    static long parseId(String raw) {
        if (!INTEGER.matcher(raw).matches()) {
            throw new MalformedRequestException("Path id must be an integer");
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new MalformedRequestException("Path id is outside the int64 range");
        }
    }
}
