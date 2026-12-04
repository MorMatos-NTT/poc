package com.example.backend.people.web;

import com.example.backend.people.domain.MalformedRequestException;
import com.example.backend.people.domain.PersonNotFoundException;
import com.example.backend.people.domain.ValidationFailedException;
import com.example.contracts.people.Error;
import com.example.contracts.people.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain failures to contract error bodies: codes only, never localised text. */
@RestControllerAdvice(basePackageClasses = PersonController.class)
class PeopleExceptionHandler {

    @ExceptionHandler(PersonNotFoundException.class)
    ResponseEntity<Error> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new Error(ErrorCode.PERSON_NOT_FOUND));
    }

    @ExceptionHandler(MalformedRequestException.class)
    ResponseEntity<Error> malformed() {
        return ResponseEntity.badRequest().body(new Error(ErrorCode.MALFORMED_REQUEST));
    }

    @ExceptionHandler(ValidationFailedException.class)
    ResponseEntity<Error> validationFailed(ValidationFailedException e) {
        return ResponseEntity.badRequest()
                .body(new Error(ErrorCode.VALIDATION_FAILED).fieldErrors(e.fieldErrors()));
    }
}
