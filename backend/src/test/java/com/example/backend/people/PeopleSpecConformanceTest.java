package com.example.backend.people;

import static com.atlassian.oai.validator.mockmvc.OpenApiValidationMatchers.openApi;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.whitelist.ValidationErrorsWhitelist;
import com.atlassian.oai.validator.whitelist.rule.WhitelistRules;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * Spec conformance: real responses are validated against the contract {@code openapi/people.yaml} 0.1.0
 * (copy under {@code src/test/resources/contract}, identical to git tag {@code contracts/v0.1.0}).
 * A mismatch in status, headers or body schema fails the build.
 */
class PeopleSpecConformanceTest extends PeopleApiTestSupport {

    private static final String SPEC = "contract/people-0.1.0.yaml";

    /** Validates the response, and the request too. */
    private static final ResultMatcher CONFORMS = openApi().isValid(SPEC);

    /**
     * Validates the response only. Used for deliberately invalid requests (the contract states that the backend is
     * lenient and reports invalid input with 400 codes), whose request side would not pass a schema validator.
     */
    private static final ResultMatcher RESPONSE_CONFORMS = openApi().isValid(
            OpenApiInteractionValidator.createForSpecificationUrl(SPEC)
                    .withWhitelist(ValidationErrorsWhitelist.create()
                            .withRule("ignore request-side findings", WhitelistRules.isRequest()))
                    .build());

    @Test
    @Tag("US-006/AC-01")
    @Tag("US-006/AC-03")
    void listPeopleResponsesConform() throws Exception {
        list(REGISTERED).andExpect(status().isOk()).andExpect(CONFORMS);
        createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        createAsAdmin("Grace", "Murray", "1980-05-17", null);
        list(ADMIN).andExpect(status().isOk()).andExpect(CONFORMS);
    }

    @Test
    @Tag("US-006/AC-07")
    @Tag("US-006/AC-08")
    void listPeopleErrorResponsesConform() throws Exception {
        list(null).andExpect(status().isUnauthorized()).andExpect(RESPONSE_CONFORMS);
        list(NO_ROLE).andExpect(status().isForbidden()).andExpect(RESPONSE_CONFORMS);
    }

    @Test
    @Tag("US-006/AC-09")
    @Tag("US-008/AC-01")
    @Tag("US-008/AC-03")
    void getPersonResponsesConform() throws Exception {
        long id = createAsAdmin("Grace", "Murray", "1980-05-17", null);
        read(Long.toString(id), REGISTERED).andExpect(status().isOk()).andExpect(CONFORMS);
        read("424242", REGISTERED).andExpect(status().isNotFound()).andExpect(RESPONSE_CONFORMS);
        read("abc", REGISTERED).andExpect(status().isBadRequest()).andExpect(RESPONSE_CONFORMS);
        read(Long.toString(id), null).andExpect(status().isUnauthorized()).andExpect(RESPONSE_CONFORMS);
        read(Long.toString(id), NO_ROLE).andExpect(status().isForbidden()).andExpect(RESPONSE_CONFORMS);
    }

    @Test
    @Tag("US-008/AC-07")
    @Tag("US-008/AC-08")
    void createPersonResponsesConform() throws Exception {
        create(validBody(), ADMIN).andExpect(status().isCreated()).andExpect(CONFORMS);
        create(body("Grace", "Murray", "1980-05-17", null), ADMIN).andExpect(status().isCreated())
                .andExpect(CONFORMS);
    }

    @Test
    @Tag("US-008/AC-11")
    @Tag("US-008/AC-16")
    @Tag("US-008/AC-18")
    void createPersonErrorResponsesConform() throws Exception {
        create(body("", "x".repeat(51), "2999-01-01", "bad"), ADMIN)
                .andExpect(status().isBadRequest()).andExpect(RESPONSE_CONFORMS);
        create("not json", ADMIN).andExpect(status().isBadRequest()).andExpect(RESPONSE_CONFORMS);
        create(validBody(), null).andExpect(status().isUnauthorized()).andExpect(RESPONSE_CONFORMS);
        create(validBody(), REGISTERED).andExpect(status().isForbidden()).andExpect(RESPONSE_CONFORMS);
    }

    @Test
    @Tag("US-008/AC-09")
    @Tag("US-008/AC-10")
    void updatePersonResponsesConform() throws Exception {
        long id = createAsAdmin("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        update(Long.toString(id), body("Ada", "King", "1815-12-10", null), ADMIN)
                .andExpect(status().isOk()).andExpect(CONFORMS);
        update("424242", validBody(), ADMIN).andExpect(status().isNotFound()).andExpect(RESPONSE_CONFORMS);
        update("abc", validBody(), ADMIN).andExpect(status().isBadRequest()).andExpect(RESPONSE_CONFORMS);
        update(Long.toString(id), body("", "King", "1815-12-10", null), ADMIN)
                .andExpect(status().isBadRequest()).andExpect(RESPONSE_CONFORMS);
        update(Long.toString(id), validBody(), null).andExpect(status().isUnauthorized())
                .andExpect(RESPONSE_CONFORMS);
        update(Long.toString(id), validBody(), REGISTERED).andExpect(status().isForbidden())
                .andExpect(RESPONSE_CONFORMS);
    }
}
