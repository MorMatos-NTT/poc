package com.example.backend.people.domain;

import com.example.contracts.people.Person;
import com.example.contracts.people.PersonInput;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class PersonService {

    /** Unicode code point order, case-sensitive, no locale collation (US-006 AC-02). */
    static final Comparator<String> BY_CODE_POINT = (a, b) -> {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            int cpA = a.codePointAt(i);
            int cpB = b.codePointAt(j);
            if (cpA != cpB) {
                return Integer.compare(cpA, cpB);
            }
            i += Character.charCount(cpA);
            j += Character.charCount(cpB);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    };

    /** Surname, then name (both by code point), then id numerically. */
    static final Comparator<Person> LIST_ORDER = Comparator.comparing(Person::getSurname, BY_CODE_POINT)
            .thenComparing(Person::getName, BY_CODE_POINT)
            .thenComparing(Person::getId);

    private final PersonRepository repository;
    private final PersonValidator validator;

    PersonService(PersonRepository repository, PersonValidator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    public List<Person> list() {
        // Sorted in Java so the order does not depend on the database collation (ADR-0001 vs PostgreSQL).
        return repository.findAll().stream().sorted(LIST_ORDER).toList();
    }

    public Person get(long id) {
        return repository.findById(id).orElseThrow(() -> new PersonNotFoundException(id));
    }

    public Person create(PersonDraft draft) {
        PersonInput input = validator.validate(draft);
        return repository.insert(input);
    }

    /** Validation runs before the existence check (US-008: check order 400, 404). */
    public Person update(long id, PersonDraft draft) {
        PersonInput input = validator.validate(draft);
        return repository.update(id, input).orElseThrow(() -> new PersonNotFoundException(id));
    }
}
