package com.example.backend.people.web;

import com.example.backend.people.PersonNotFoundException;
import com.example.backend.people.PersonValidationException;
import com.example.contracts.people.Error;
import com.example.contracts.people.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps module exceptions to the contract's error model. Codes only, never localised text. */
@RestControllerAdvice(assignableTypes = PeopleController.class)
class PeopleExceptionHandler {

    @ExceptionHandler(PersonNotFoundException.class)
    ResponseEntity<Error> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new Error(ErrorCode.PERSON_NOT_FOUND));
    }

    @ExceptionHandler(PersonValidationException.class)
    ResponseEntity<Error> validationFailed(PersonValidationException e) {
        Error error = new Error(ErrorCode.VALIDATION_FAILED).fieldErrors(e.getFieldErrors());
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler({MalformedRequestException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Error> malformed() {
        return ResponseEntity.badRequest().body(new Error(ErrorCode.MALFORMED_REQUEST));
    }
}
