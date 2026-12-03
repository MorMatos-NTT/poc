package com.example.backend.people;

import com.example.backend.people.internal.PersonEntity;
import com.example.backend.people.internal.PersonOrdering;
import com.example.backend.people.internal.PersonRepository;
import com.example.backend.people.internal.PersonValidator;
import com.example.contracts.people.ErrorField;
import com.example.contracts.people.FieldError;
import com.example.contracts.people.Person;
import com.example.contracts.people.PersonInput;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public API of the {@code people} module: list, read, create and update a person.
 * Authorization is enforced at the web boundary (ADR-0002); this service enforces the data rules.
 */
@Service
public class PeopleService {

    private final PersonRepository repository;
    private final Clock clock;

    PeopleService(PersonRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Every person, ordered by surname, name and id (code point order, case-sensitive). */
    @Transactional(readOnly = true)
    public List<Person> list() {
        return repository.findAll().stream()
            .sorted(PersonOrdering.BY_SURNAME_NAME_ID)
            .map(PersonEntity::toPerson)
            .toList();
    }

    @Transactional(readOnly = true)
    public Person get(long id) {
        return repository.findById(id).map(PersonEntity::toPerson).orElseThrow(() -> new PersonNotFoundException(id));
    }

    /**
     * Creates a person.
     *
     * @param input the parsed payload
     * @param invalidFormatFields date fields whose JSON string was not an ISO-8601 calendar date (their value in
     *     {@code input} is {@code null})
     * @throws PersonValidationException when a field rule is broken
     */
    @Transactional
    public Person create(PersonInput input, Set<ErrorField> invalidFormatFields) {
        validate(input, invalidFormatFields);
        return repository.save(PersonEntity.from(input)).toPerson();
    }

    /**
     * Replaces an existing person. Validation runs before the existence check (check order 400, 404).
     *
     * @throws PersonValidationException when a field rule is broken
     * @throws PersonNotFoundException when no person has the id
     */
    @Transactional
    public Person update(long id, PersonInput input, Set<ErrorField> invalidFormatFields) {
        validate(input, invalidFormatFields);
        PersonEntity entity = repository.findById(id).orElseThrow(() -> new PersonNotFoundException(id));
        entity.replaceWith(input);
        return repository.save(entity).toPerson();
    }

    private void validate(PersonInput input, Set<ErrorField> invalidFormatFields) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        List<FieldError> errors = PersonValidator.validate(input, invalidFormatFields, today);
        if (!errors.isEmpty()) {
            throw new PersonValidationException(errors);
        }
    }
}
