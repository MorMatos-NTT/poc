package com.example.backend.people.web;

import com.example.backend.people.domain.MalformedRequestException;
import com.example.backend.people.domain.PersonDraft;
import com.example.backend.people.domain.PersonService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operations {@code listPeople}, {@code getPerson}, {@code createPerson}, {@code updatePerson} of
 * {@code openapi/people.yaml} 0.1.0. Authentication and role checks (401, 403) run before this controller in the
 * security filter chain; here the order is 400 (path id, then body) before 404.
 */
@RestController
@RequestMapping("/people")
class PersonController {

    private static final Pattern INTEGER = Pattern.compile("-?\\d+");

    private final PersonService service;
    private final PersonInputReader reader;

    PersonController(PersonService service, PersonInputReader reader) {
        this.service = service;
        this.reader = reader;
    }

    @GetMapping
    List<Person> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    Person get(@PathVariable String id) {
        return service.get(parseId(id));
    }

    @PostMapping
    ResponseEntity<Person> create(@RequestBody(required = false) byte[] body) {
        PersonDraft draft = reader.read(body);
        Person created = service.create(draft);
        return ResponseEntity.created(URI.create("/people/" + created.getId())).body(created);
    }

    @PutMapping("/{id}")
    Person update(@PathVariable String id, @RequestBody(required = false) byte[] body) {
        long personId = parseId(id);
        PersonDraft draft = reader.read(body);
        return service.update(personId, draft);
    }

    /** A path id that is not an integer or is outside the int64 range is {@code MALFORMED_REQUEST} (US-008 AC-19). */
    private static long parseId(String raw) {
        if (!INTEGER.matcher(raw).matches()) {
            throw new MalformedRequestException("Path id is not an integer");
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new MalformedRequestException("Path id is outside the int64 range");
        }
    }
}
