package com.example.backend.people.web;

/** The request cannot be interpreted: unreadable body, wrong JSON type, or a path id that is not an int64. */
class MalformedRequestException extends RuntimeException {

    MalformedRequestException(String message) {
        super(message);
    }
}
