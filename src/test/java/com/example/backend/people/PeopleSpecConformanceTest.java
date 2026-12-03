package com.example.backend.people;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.ValidationReport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec conformance: real responses (and valid requests) are validated against the pinned contract
 * {@code openapi/people.yaml} version 0.1.0. A mismatch fails the build.
 * The contracts checkout is read from {@code ../contracts} (override with {@code -Dcontracts.dir=...}).
 */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class PeopleSpecConformanceTest extends PeopleApiTestSupport {

    static final String PINNED_VERSION = "0.1.0";

    static OpenApiInteractionValidator validator;

    @BeforeAll
    static void loadPinnedSpec() throws IOException {
        Path spec = Path.of(System.getProperty("contracts.dir", "../contracts")).resolve("openapi/people.yaml")
            .toAbsolutePath().normalize();
        String text = Files.readString(spec, StandardCharsets.UTF_8);
        Matcher version = Pattern.compile("(?m)^  version:\\s*'?([^'\\s]+)'?\\s*$").matcher(text);
        assertThat(version.find()).as("info.version in %s", spec).isTrue();
        assertThat(version.group(1)).as("pinned contract version").isEqualTo(PINNED_VERSION);
        validator = OpenApiInteractionValidator.createFor(spec.toUri().toString()).build();
    }

    /** Validates the response, and the request too when {@code validRequest} (invalid requests are rejected by design). */
    private void conforms(ResultActions actions, boolean validRequest) throws Exception {
        MvcResult result = actions.andReturn();
        var req = result.getRequest();
        SimpleRequest.Builder request = new SimpleRequest.Builder(req.getMethod(), req.getRequestURI())
            .withHeader("Cookie", "JSESSIONID=simulated"); // sessionCookie security scheme; roles are simulated
        String body = req.getContentAsString();
        if (body != null && !body.isEmpty()) {
            request.withContentType("application/json").withBody(body);
        }
        var res = result.getResponse();
        SimpleResponse.Builder response = SimpleResponse.Builder.status(res.getStatus());
        if (res.getContentType() != null) {
            response.withContentType(res.getContentType());
        }
        if (res.getHeader("Location") != null) {
            response.withHeader("Location", res.getHeader("Location"));
        }
        String responseBody = res.getContentAsString(StandardCharsets.UTF_8);
        if (!responseBody.isEmpty()) {
            response.withBody(responseBody);
        }
        Request builtRequest = request.build();
        ValidationReport report = validRequest
            ? validator.validate(builtRequest, response.build())
            : validator.validateResponse(builtRequest.getPath(), builtRequest.getMethod(), response.build());
        assertThat(report.getMessages()).as("%s %s -> %d", req.getMethod(), req.getRequestURI(), res.getStatus())
            .isEmpty();
    }

    @Test
    void shouldDetectAResponseThatBreaksTheContract() {
        // Guards against a vacuous validator: Person requires dateOfDeath to be present (null when unknown).
        SimpleResponse missingDateOfDeath = SimpleResponse.Builder.ok().withContentType("application/json")
            .withBody("[{\"id\":1,\"name\":\"A\",\"surname\":\"B\",\"dateOfBirth\":\"1980-01-01\"}]").build();

        assertThat(validator.validateResponse("/people", Request.Method.GET, missingDateOfDeath).hasErrors()).isTrue();
    }

    @Test
    @Tag("US-006/AC-01")
    @Tag("US-006/AC-03")
    @Tag("US-006/AC-05")
    void listPeopleResponsesConformToTheContract() throws Exception {
        conforms(list(REGISTERED), true); // empty catalogue
        createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));
        createAsAdmin(person("Grace", "Murray", "1980-05-17", null));
        conforms(list(REGISTERED), true);
        conforms(list(ADMIN), true);
    }

    @Test
    @Tag("US-006/AC-07")
    @Tag("US-006/AC-08")
    void listPeopleErrorsConformToTheContract() throws Exception {
        conforms(list(null), true);
        conforms(list(OTHER_ROLE), true);
    }

    @Test
    @Tag("US-006/AC-09")
    @Tag("US-008/AC-01")
    @Tag("US-008/AC-03")
    void getPersonResponsesConformToTheContract() throws Exception {
        long id = createAsAdmin(person("Grace", "Murray", "1980-05-17", null));
        conforms(read(REGISTERED, String.valueOf(id)), true);
        conforms(read(ADMIN, String.valueOf(id)), true);
        conforms(read(REGISTERED, "987654321"), true);
    }

    @Test
    @Tag("US-008/AC-04")
    @Tag("US-008/AC-05")
    @Tag("US-008/AC-19")
    void getPersonErrorsConformToTheContract() throws Exception {
        conforms(read(null, "1"), true);
        conforms(read(OTHER_ROLE, "1"), true);
        conforms(read(REGISTERED, "abc"), false); // an invalid path id is rejected by design
    }

    @Test
    @Tag("US-008/AC-07")
    @Tag("US-008/AC-08")
    void createPersonResponsesConformToTheContract() throws Exception {
        conforms(create(ADMIN, person("Grace", "Murray", "1980-05-17", null)), true);
        conforms(create(ADMIN, person("Ada", "Lovelace", "1815-12-10", "1852-11-27")), true);
        conforms(create(ADMIN, "{\"name\":\"Grace\",\"surname\":\"Murray\",\"dateOfBirth\":\"1980-05-17\"}"), true);
    }

    @Test
    @Tag("US-008/AC-06")
    @Tag("US-008/AC-11")
    @Tag("US-008/AC-16")
    @Tag("US-008/AC-18")
    void createPersonErrorsConformToTheContract() throws Exception {
        conforms(create(null, validPerson()), true);
        conforms(create(REGISTERED, validPerson()), true);
        conforms(create(ADMIN, "{\"name\":\"\",\"surname\":\"" + "s".repeat(51)
            + "\",\"dateOfBirth\":\"2026-12-03\",\"dateOfDeath\":\"x\"}"), false);
        conforms(create(ADMIN, "{\"name\":5}"), false);
        conforms(create(ADMIN, "{not json"), false);
    }

    @Test
    @Tag("US-008/AC-09")
    @Tag("US-008/AC-10")
    void updatePersonResponsesConformToTheContract() throws Exception {
        long id = createAsAdmin(person("Ada", "Lovelace", "1815-12-10", "1852-11-27"));
        conforms(update(ADMIN, String.valueOf(id), person("Ada", "King", "1815-12-10", "1852-11-27")), true);
        conforms(update(ADMIN, String.valueOf(id), person("Ada", "King", "1815-12-10", null)), true);
        conforms(update(ADMIN, "987654321", validPerson()), true);
    }

    @Test
    @Tag("US-008/AC-04")
    @Tag("US-008/AC-06")
    @Tag("US-008/AC-18")
    @Tag("US-008/AC-19")
    void updatePersonErrorsConformToTheContract() throws Exception {
        conforms(update(null, "1", validPerson()), true);
        conforms(update(REGISTERED, "1", validPerson()), true);
        conforms(update(ADMIN, "1", "{\"name\":\"\"}"), false);
        conforms(update(ADMIN, "abc", validPerson()), false);
        conforms(update(ADMIN, "1", "[]"), false);
    }

}
