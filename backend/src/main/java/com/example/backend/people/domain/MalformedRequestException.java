package com.example.backend.people.domain;

/** The request is not processable as sent: unreadable body, wrong JSON type, or a path id that is not an int64. */
public class MalformedRequestException extends RuntimeException {

    public MalformedRequestException(String message) {
        super(message);
    }
}
