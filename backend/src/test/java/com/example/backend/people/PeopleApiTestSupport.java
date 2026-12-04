package com.example.backend.people;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Shared helpers for the API tests. Roles are simulated (ADR-0002); test data is created only through
 * {@code POST /people} by an {@code OSMDbAdmin} session; the clock is fixed (see {@link FixedClockTestConfig}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockTestConfig.class)
abstract class PeopleApiTestSupport {

    static final RequestPostProcessor REGISTERED = user("reader").roles("Registered");
    static final RequestPostProcessor ADMIN = user("admin").roles("OSMDbAdmin");
    static final RequestPostProcessor ADMIN_AND_REGISTERED = user("both").roles("Registered", "OSMDbAdmin");
    static final RequestPostProcessor NO_ROLE = user("nobody").roles();
    static final RequestPostProcessor OTHER_ROLE = user("other").roles("Visitor");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void emptyCatalogue() {
        jdbc.update("DELETE FROM person");
    }

    int rowCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM person", Integer.class);
    }

    ResultActions list(RequestPostProcessor session) throws Exception {
        return mvc.perform(session == null ? get("/people") : get("/people").with(session));
    }

    ResultActions read(String id, RequestPostProcessor session) throws Exception {
        return mvc.perform(session == null ? get("/people/{id}", id) : get("/people/{id}", id).with(session));
    }

    ResultActions create(String body, RequestPostProcessor session) throws Exception {
        var request = post("/people").contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(session == null ? request : request.with(session));
    }

    ResultActions update(String id, String body, RequestPostProcessor session) throws Exception {
        var request = put("/people/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(session == null ? request : request.with(session));
    }

    /** Creates a person as an administrator and returns its id. */
    long createAsAdmin(String name, String surname, String dateOfBirth, String dateOfDeath) throws Exception {
        MvcResult result = create(body(name, surname, dateOfBirth, dateOfDeath), ADMIN)
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    static String body(String name, String surname, String dateOfBirth, String dateOfDeath) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"name\":").append(quote(name));
        sb.append(",\"surname\":").append(quote(surname));
        sb.append(",\"dateOfBirth\":").append(quote(dateOfBirth));
        sb.append(",\"dateOfDeath\":").append(quote(dateOfDeath));
        return sb.append('}').toString();
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    static String validBody() {
        return body("Ada", "Lovelace", "1815-12-10", "1852-11-27");
    }

    /**
     * Asserts a {@code 400 VALIDATION_FAILED} whose {@code fieldErrors} are exactly the given pairs
     * (field, code, field, code, ...), in that order.
     */
    static ResultMatcher validationFailed(String... fieldAndCode) {
        return result -> {
            status().isBadRequest().match(result);
            jsonPath("$.code").value("VALIDATION_FAILED").match(result);
            jsonPath("$.fieldErrors.length()").value(fieldAndCode.length / 2).match(result);
            for (int i = 0; i < fieldAndCode.length; i += 2) {
                jsonPath("$.fieldErrors[" + (i / 2) + "].field").value(fieldAndCode[i]).match(result);
                jsonPath("$.fieldErrors[" + (i / 2) + "].code").value(fieldAndCode[i + 1]).match(result);
            }
        };
    }

    /** Asserts a {@code 400 MALFORMED_REQUEST} without {@code fieldErrors}. */
    static ResultMatcher malformed() {
        return result -> {
            status().isBadRequest().match(result);
            jsonPath("$.code").value("MALFORMED_REQUEST").match(result);
            jsonPath("$.fieldErrors").doesNotExist().match(result);
        };
    }
}