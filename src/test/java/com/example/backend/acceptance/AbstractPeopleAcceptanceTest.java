package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.Application;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.provider.Arguments;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Black-box acceptance base: HTTP only, no backend class except {@link Application}.
 * A fresh application context (and therefore a fresh embedded database) is created for every test method.
 */
@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
abstract class AbstractPeopleAcceptanceTest {

    static final String TODAY = "2026-12-03";
    static final String YESTERDAY = "2026-12-02";
    static final String TOMORROW = "2026-12-04";
    static final String MAX_ID = "9223372036854775807";

    enum Op {
        CREATE, UPDATE
    }

    @Autowired
    protected MockMvc mvc;

    @MockitoBean
    protected Clock clock;

    /** Id of the pre-existing person for {@link Op#UPDATE}; set by {@link #seed(Op)}. */
    protected long seedId;

    @BeforeEach
    void fixClockAtTenUtc() {
        fixClock(Instant.parse("2026-12-03T10:00:00Z"));
    }

    protected void fixClock(Instant instant) {
        when(clock.instant()).thenReturn(instant);
        when(clock.millis()).thenReturn(instant.toEpochMilli());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.withZone(any())).thenReturn(clock);
    }

    // ---- simulated users (ADR-0002); null means anonymous ----

    protected static RequestPostProcessor admin() {
        return user("admin").roles("OSMDbAdmin");
    }

    protected static RequestPostProcessor registered() {
        return user("reader").roles("Registered");
    }

    protected static RequestPostProcessor otherRole() {
        return user("guest").roles("Guest");
    }

    protected static RequestPostProcessor noRole() {
        return user("nobody").roles();
    }

    // ---- requests ----

    protected ResultActions get(String urlTemplate, RequestPostProcessor user, Object... vars) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.get(urlTemplate, vars)
                .accept(MediaType.APPLICATION_JSON);
        return mvc.perform(user == null ? request : request.with(user));
    }

    protected ResultActions post(String json, RequestPostProcessor user) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.post("/people")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(json.getBytes(StandardCharsets.UTF_8))
                .with(csrf());
        return mvc.perform(user == null ? request : request.with(user));
    }

    protected ResultActions put(Object id, String json, RequestPostProcessor user) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.put("/people/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(json.getBytes(StandardCharsets.UTF_8))
                .with(csrf());
        return mvc.perform(user == null ? request : request.with(user));
    }

    // ---- data setup: only through POST /people as OSMDbAdmin ----

    protected Map<String, Object> createPerson(PersonBody body) throws Exception {
        return asMap(post(body.json(), admin()).andExpect(status().isCreated()));
    }

    protected long createPersonId(PersonBody body) throws Exception {
        return idOf(createPerson(body));
    }

    protected long createPersonId(String name, String surname, String dob, String dod) throws Exception {
        return createPersonId(PersonBody.of(name, surname, dob, dod));
    }

    /** For {@link Op#UPDATE} creates the existing person that later requests replace. */
    protected void seed(Op op) throws Exception {
        if (op == Op.UPDATE) {
            seedId = createPersonId("Seed", "Original", "1900-01-01", "1950-01-01");
        }
    }

    protected ResultActions send(Op op, String json) throws Exception {
        return op == Op.CREATE ? post(json, admin()) : put(seedId, json, admin());
    }

    protected int successStatus(Op op) {
        return op == Op.CREATE ? 201 : 200;
    }

    /** Raw body of {@code GET /people} as OSMDbAdmin, used to prove that a failed request changed nothing. */
    protected String snapshot() throws Exception {
        return text(get("/people", admin()).andExpect(status().isOk()));
    }

    // ---- response reading ----

    protected static String text(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected static Map<String, Object> asMap(ResultActions result) throws Exception {
        return JsonPath.parse(text(result)).read("$");
    }

    protected static List<Map<String, Object>> asList(ResultActions result) throws Exception {
        return JsonPath.parse(text(result)).read("$");
    }

    protected static long idOf(Map<String, Object> person) {
        return ((Number) person.get("id")).longValue();
    }

    protected List<Map<String, Object>> listAs(RequestPostProcessor user) throws Exception {
        return asList(get("/people", user).andExpect(status().isOk()));
    }

    // ---- assertions ----

    protected static void assertPerson(Map<String, Object> person, String name, String surname, String dob, String dod) {
        assertThat(person).containsOnlyKeys("id", "name", "surname", "dateOfBirth", "dateOfDeath");
        assertThat(person.get("id")).isInstanceOf(Number.class);
        assertThat(person).containsEntry("name", name)
                .containsEntry("surname", surname)
                .containsEntry("dateOfBirth", dob)
                .containsEntry("dateOfDeath", dod);
    }

    protected ResultActions expectJson(ResultActions result, int status) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    /** Error with a code and no field errors (everything except VALIDATION_FAILED). */
    protected ResultActions expectError(ResultActions result, int status, String code) throws Exception {
        return expectJson(result, status)
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    /** 400 VALIDATION_FAILED with exactly these "field:CODE" entries, in this order. */
    protected void expectValidation(ResultActions result, String... fieldCodes) throws Exception {
        expectJson(result, 400).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        List<Map<String, Object>> fieldErrors = JsonPath.parse(text(result)).read("$.fieldErrors");
        assertThat(fieldErrors).allSatisfy(entry -> assertThat(entry).containsOnlyKeys("field", "code"));
        assertThat(fieldErrors.stream().map(e -> e.get("field") + ":" + e.get("code")).toList())
                .containsExactly(fieldCodes);
    }

    // ---- parameter sources ----

    /** Repeats every case for each of the two write operations; the operation is the first argument. */
    protected static Stream<Arguments> forEachOp(Object[]... cases) {
        return Arrays.stream(Op.values()).flatMap(op -> Arrays.stream(cases).map(c -> {
            Object[] args = new Object[c.length + 1];
            args[0] = op;
            System.arraycopy(c, 0, args, 1, c.length);
            return Arguments.of(args);
        }));
    }
}
