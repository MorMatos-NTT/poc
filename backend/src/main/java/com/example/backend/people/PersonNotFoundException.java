package com.example.backend.people;

/** Raised when no person has the requested id (error code {@code PERSON_NOT_FOUND}). */
public class PersonNotFoundException extends RuntimeException {

    private final long id;

    public PersonNotFoundException(long id) {
        super("Person not found: " + id);
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
