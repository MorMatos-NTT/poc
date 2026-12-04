/**
 * Module {@code people} (US-006, US-008): list, read, create and update a person.
 *
 * <p>Contract: {@code openapi/people.yaml} 0.1.0. The module exposes only HTTP; there is no Java API for other
 * modules. Internals live in the sub-packages {@code web}, {@code domain} and {@code config}.
 */
@ApplicationModule(displayName = "People")
package com.example.backend.people;

import org.springframework.modulith.ApplicationModule;
