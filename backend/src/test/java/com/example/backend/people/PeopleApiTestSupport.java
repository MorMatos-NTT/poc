package com.example.backend.people;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Shared helpers for the people API tests: simulated sessions (ADR-0002) and request builders. */
abstract class PeopleApiTestSupport {

    static final RequestPostProcessor REGISTERED = user("registered").roles("Registered");
    static final RequestPostProcessor ADMIN = user("admin").roles("OSMDbAdmin");
    static final RequestPostProcessor REGISTERED_AND_ADMIN = user("both").roles("Registered", "OSMDbAdmin");
    static final RequestPostProcessor OTHER_ROLE = user("other").roles("Guest");
    static final RequestPostProcessor NO_ROLE = user("norole").roles();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void emptyCatalogue() {
        jdbc.update("DELETE FROM person");
    }

    ResultActions list(RequestPostProcessor session) throws Exception {
        return mvc.perform(withSession(get("/people"), session));
    }

    ResultActions read(RequestPostProcessor session, String id) throws Exception {
        return mvc.perform(withSession(get("/people/{id}", id), session));
    }

    ResultActions create(RequestPostProcessor session, String json) throws Exception {
        return mvc.perform(withSession(post("/people"), session).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions update(RequestPostProcessor session, String id, String json) throws Exception {
        return mvc.perform(
            withSession(put("/people/{id}", id), session).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Creates a person through {@code POST /people} as an administrator and returns its id. */
    long createAsAdmin(String json) throws Exception {
        MvcResult result = create(ADMIN, json).andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new AssertionError("Seeding failed: " + result.getResponse().getContentAsString());
        }
        String location = result.getResponse().getHeader("Location");
        return Long.parseLong(location.substring("/people/".length()));
    }

    static String person(String name, String surname, String dateOfBirth, String dateOfDeath) {
        String death = dateOfDeath == null ? "null" : "\"" + dateOfDeath + "\"";
        return "{\"name\":\"%s\",\"surname\":\"%s\",\"dateOfBirth\":\"%s\",\"dateOfDeath\":%s}"
            .formatted(name, surname, dateOfBirth, death);
    }

    static String validPerson() {
        return person("Ada", "Lovelace", "1815-12-10", "1852-11-27");
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder withSession(
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
        RequestPostProcessor session) {
        return session == null ? builder : builder.with(session);
    }
}
