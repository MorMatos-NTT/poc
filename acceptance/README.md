# People module: backend acceptance suite

Executable, black-box acceptance tests for the `people` module, written only from the frozen contract
(`contracts/openapi/people.yaml`), the stories `US-006` and `US-008`, and ADR-0001 / ADR-0002.
They know nothing about the implementation: no repository, service, controller or generated DTO class is used.
Only `com.example.backend.Application` is referenced. Every request goes through Spring MockMvc and every
assertion is on status, headers and JSON content.

Coverage of the acceptance criteria is in [`AC-MAP.md`](AC-MAP.md): 28 of 28 backend ACs have at least one test.

## Layout

```
acceptance/
  README.md
  AC-MAP.md
  src/test/java/com/example/backend/acceptance/
    AbstractPeopleAcceptanceTest.java   base class: context, fixed Clock, users, request and assertion helpers
    PersonBody.java                     raw JSON body builder (can send any JSON type for any field)
    ListPeopleAcceptanceTest.java       US-006  GET /people
    GetPersonAcceptanceTest.java        US-008  GET /people/{id}
    CreatePersonAcceptanceTest.java     US-008  POST /people (success, 401/403)
    UpdatePersonAcceptanceTest.java     US-008  PUT /people/{id} (success, 401/403/404, malformed id)
    PersonValidationAcceptanceTest.java US-008  400 rules on POST and PUT (each case runs for both)
```

Every test carries `@Tag("US-0nn/AC-nn")` and the same qualified id in its display name or parameterized
name, so both a tag filter and the repo gate (which greps for `AC-nn`) find it.

## IDE and standalone use

`pom.xml` in this folder makes it a Maven project, so IDEs resolve JUnit, AssertJ and the Spring test libraries. It compiles the sources and resources of `../backend` together with the suite, so no copy is needed to compile or run it:

```powershell
cd poc\acceptance
..\backend\mvnw.cmd -B "-Dtest=com.example.backend.acceptance.**" test
```

Keep its dependencies in sync with `../backend/pom.xml`. It uses the backend's `src/test/resources`, so the database settings under test are the backend's own. If the IDE still shows import errors after opening the folder, run "Java: Clean Java Language Server Workspace".

## Copy and run

1. Copy the test folder into the backend, keeping the package path:

   ```powershell
   Copy-Item -Recurse -Force poc\acceptance\src\test\java\com\example\backend\acceptance `
     poc\backend\src\test\java\com\example\backend\
   ```

   The result is `poc\backend\src\test\java\com\example\backend\acceptance\*.java`.

2. Add the extra test dependency to `poc\backend\pom.xml` (see below), then run from `poc\backend`:

   ```powershell
   .\mvnw.cmd -B -Dtest='com.example.backend.acceptance.**' test
   ```

   **Pattern caveat (verified):** with Surefire 3.5.x the pattern `com.example.backend.acceptance.*`
   (a single star) is read as "class `com.example.backend.acceptance`, method `*`" and fails with
   `No tests matching pattern ... were executed`. Use `com.example.backend.acceptance.**` (shown above),
   `com.example.backend.acceptance.*Test` or `-Dtest='*AcceptanceTest'` instead.

   To run one story or AC only: `.\mvnw.cmd -B -Dgroups='US-008/AC-14' -Dtest='com.example.backend.acceptance.**' test`.

The suite was compiled, and run in full (259 test invocations), against a throwaway fake implementation of the
contract in a temporary project with the same parent (Spring Boot 4.0.5) and Spring Modulith 2.0.10. The fake is not
part of this folder. The real backend has not been run against it.

## Extra dependencies the backend needs

The current `poc\backend\pom.xml` has `spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`
and the Modulith starters. The suite additionally needs:

| Scope | Artifact | Why |
| --- | --- | --- |
| compile | `org.springframework.boot:spring-boot-starter-security` | the implementation enforces roles from the security context (ADR-0002); not in the pom yet |
| test | `org.springframework.boot:spring-boot-starter-security-test` | `spring-security-test`: `user(...).roles(...)`, `csrf()`; Boot 4 starter, version managed by the parent |

Everything else comes from the existing test starters: JUnit 5 and `junit-jupiter-params`, AssertJ, Mockito
(`@MockitoBean`), and `com.jayway.jsonpath:json-path`. For persistence the implementation needs an embedded H2 in
PostgreSQL mode (ADR-0001); the suite does not mention the database.

Boot 4 package names used (they moved from Boot 3):
- `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` (module `spring-boot-webmvc-test`)
- `org.springframework.test.context.bean.override.mockito.MockitoBean`
- `org.springframework.boot.test.context.SpringBootTest`

## Assumptions the suite makes about the implementation

Contract-derived rules are tested as written. The following are technical assumptions about how the implementation
is wired; a failure caused by one of them is a wiring problem, not a contract problem.

1. **Application and Boot.** `com.example.backend.Application` is the `@SpringBootApplication` class; Spring Boot 4.0.x.
2. **Clock (contract assumption A-1).** "Today" comes from an injectable `java.time.Clock` bean. The suite replaces it with
   `@MockitoBean Clock`, stubbed in `@BeforeEach` (`instant()` = `2026-12-03T10:00:00Z`, `getZone()` = UTC, `millis()`,
   `withZone(any())`). Consequences: the implementation must read the Clock at request time (not cache the date at
   startup), must not call it during context start (the mock returns `null` until stubbed), and must derive the date in
   UTC (`LocalDate.now(clock)` works). Two tests move the clock to `23:59:59Z` and to the next day `00:00:00Z`.
3. **Roles.** Roles are the authorities produced by `roles("Registered")` / `roles("OSMDbAdmin")`, that is `ROLE_Registered`
   and `ROLE_OSMDbAdmin` (case-sensitive). Unrelated users are `roles("Guest")` and a user with no roles. Anonymous requests
   carry no authentication at all. No role inheritance: `OSMDbAdmin` alone reads; `Registered` alone cannot write.
4. **Security is applied to MockMvc.** `spring-security-test` is on the classpath so Boot's MockMvc auto-configuration applies
   the security filter chain, and `user(...)` post-processors take effect.
5. **Error bodies come from the application.** `401 {"code":"UNAUTHENTICATED"}` and `403 {"code":"FORBIDDEN"}` are produced as
   JSON by the implementation (entry point and access-denied handler), as the contract states, not by Spring defaults.
   All JSON responses (success and error) are `application/json`.
6. **CSRF.** The suite always sends a valid CSRF token on `POST` and `PUT` (out of scope per the contract). The implementation may
   keep CSRF enabled or disabled; 401/403 results must not depend on it when a token is present.
7. **Isolation.** `@DirtiesContext(BEFORE_EACH_TEST_METHOD)` builds a fresh context per test, so the embedded database must
   be new for each context. Boot's default (`spring.datasource.generate-unique-name=true`) does that. A fixed in-memory
   URL such as `jdbc:h2:mem:people;DB_CLOSE_DELAY=-1` would leak data between tests and break the suite.
   Test data is created only through `POST /people` as `OSMDbAdmin`; no seeding, no repository access.
   Ids are never assumed to start at 1. The numeric-id ordering test creates 12 identical people and expects
   ascending numeric order; it can only tell numeric from lexicographic order if the generated ids cross a digit boundary
   (for example 9 to 10), which holds for a sequence starting at 1 or a similar small value.
8. **Location header.** Asserted exactly as `/people/{id}` (relative, as in the contract); an absolute URL fails.
9. **Request encoding.** Bodies are sent as UTF-8 bytes with `Content-Type: application/json` (no charset parameter), either
   with `\uXXXX` escapes or with raw UTF-8 characters (the 50/51 code point tests run both ways). Responses are read as UTF-8.
10. **Whitespace-only text.** `"   "` is treated as blank, so `REQUIRED` (stated in the US-008 open questions as an assumption
    and consistent with "blank" in AC-11). Values are never trimmed by the tests; stored values are expected back as sent.
11. **Unknown properties.** An `id` in the body of `POST`/`PUT` is ignored (contract: "Unknown properties (including `id`) are ignored").
12. **Date literals.** Invalid-format samples are `2020-13-40`, `10/05/2020`, `2020-02-30`, `2021-02-29`, `2020-5-1`
    (no zero padding), `2020-05-10T10:00:00`, `2020-05-10T10:00:00Z` and `not a date`.

## Not tested on purpose (ambiguous or outside the contract)

- Empty string for a date field (`"dateOfBirth": ""`): the contract does not say whether it is `REQUIRED` or `INVALID_FORMAT`.
- Empty request body, or a top-level JSON value that is not an object (`[]`, `"x"`, `1`): "not readable JSON" is not defined for them.
- ISO-8601 basic format (`20200510`) and padded or offset variants: the contract only says "ISO-8601 calendar date".
- A future `dateOfDeath`: an open question in US-008; no AC constrains it.
- Unknown query parameters on `GET /people`: the contract says there are none, not how extras are treated.
- `5xx` format, CSRF failures, concurrency, the login flow and the cookie scheme: outside the frozen contract (ADR-0002).
- Everything listed under "Out of backend scope" in US-006 and US-008 (screens, messages, navigation).
