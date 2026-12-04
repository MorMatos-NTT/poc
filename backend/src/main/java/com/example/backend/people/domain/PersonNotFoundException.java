package com.example.backend.people.domain;

/** No person has the requested id. */
public class PersonNotFoundException extends RuntimeException {

    public PersonNotFoundException(long id) {
        super("Person " + id + " not found");
    }
}
