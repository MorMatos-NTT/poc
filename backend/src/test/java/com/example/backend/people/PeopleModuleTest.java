package com.example.backend.people;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

/** Boots only the {@code people} module (no other module's beans) and exercises the create/read round trip. */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import(FixedClockTestConfig.class)
class PeopleModuleTest {

    @Autowired
    MockMvc mvc;

    @Test
    @Tag("US-006/AC-01")
    @Tag("US-008/AC-07")
    void shouldCreateAndListAPersonWithOnlyThePeopleModuleLoaded() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/people")
                        .contentType("application/json")
                        .content("{\"name\":\"Ada\",\"surname\":\"Lovelace\",\"dateOfBirth\":\"1815-12-10\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user("admin").roles("OSMDbAdmin")))
                .andExpect(status().isCreated());

        mvc.perform(MockMvcRequestBuilders.get("/people")
                        .with(SecurityMockMvcRequestPostProcessors.user("reader").roles("Registered")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.surname == 'Lovelace')]").exists());
    }
}
