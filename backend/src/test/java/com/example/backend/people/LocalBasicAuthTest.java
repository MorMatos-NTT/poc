package com.example.backend.people;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

/** Manual-testing profile: HTTP Basic with the two dummy users; same role rules as ADR-0002. */
@ActiveProfiles("local")
@Tag("ADR-0002/local-basic-auth")
class LocalBasicAuthTest extends PeopleApiTestSupport {

    private static final String BODY = "{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}";

    @Test
    void shouldChallengeWhenNoCredentialsAreSent() throws Exception {
        mvc.perform(get("/people"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"people\""))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void shouldRejectWrongPassword() throws Exception {
        mvc.perform(get("/people").with(httpBasic("admin", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void shouldLetAdminCreateAndRead() throws Exception {
        mvc.perform(post("/people").with(httpBasic("admin", "admin123")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
        mvc.perform(get("/people").with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].surname").value("Lovelace"));
    }

    @Test
    void shouldLetRegisteredReadButNotWrite() throws Exception {
        mvc.perform(get("/people").with(httpBasic("registered", "registered123"))).andExpect(status().isOk());
        mvc.perform(post("/people").with(httpBasic("registered", "registered123"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
