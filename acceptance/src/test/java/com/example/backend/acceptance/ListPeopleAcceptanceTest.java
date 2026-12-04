package com.example.backend.acceptance;

import static org.assertj.core.api.Assertions.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** US-006: GET /people. */
class ListPeopleAcceptanceTest extends AbstractPeopleAcceptanceTest {

    private static final String ISO_DATE = "\\d{4}-\\d{2}-\\d{2}";

    private List<Long> idsInOrder() throws Exception {
        return listAs(registered()).stream().map(AbstractPeopleAcceptanceTest::idOf).toList();
    }

    @Test
    @Tag("US-006/AC-01")
    @DisplayName("US-006/AC-01 Registered gets every person with exactly the five fields")
    void shouldListEveryPersonWithExactlyTheContractFields() throws Exception {
        long first = createPersonId("Grace", "Murray", "1980-05-17", null);
        long second = createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        long third = createPersonId("Alan", "Turing", "1912-06-23", "1954-06-07");

        List<Map<String, Object>> people = asList(expectJson(get("/people", registered()), 200));

        assertThat(people).hasSize(3);
        assertThat(people).allSatisfy(p -> {
            assertThat(p).containsOnlyKeys("id", "name", "surname", "dateOfBirth", "dateOfDeath");
            assertThat(p.get("id")).isInstanceOf(Number.class);
            assertThat((String) p.get("dateOfBirth")).matches(ISO_DATE);
        });
        assertThat(people.stream().map(AbstractPeopleAcceptanceTest::idOf).toList())
                .containsExactlyInAnyOrder(first, second, third);
        Map<String, Object> grace = people.stream().filter(p -> idOf(p) == first).findFirst().orElseThrow();
        assertPerson(grace, "Grace", "Murray", "1980-05-17", null);
    }

    @Test
    @Tag("US-006/AC-01")
    @DisplayName("US-006/AC-01 The list is not paginated: 105 people are all returned in one response")
    void shouldReturnTheWholeCatalogueWithoutPagination() throws Exception {
        List<Long> created = new ArrayList<>();
        for (int i = 0; i < 105; i++) {
            created.add(createPersonId("N" + i, "Same", "1990-01-01", null));
        }

        assertThat(idsInOrder()).hasSize(105).containsExactlyInAnyOrderElementsOf(created);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 Surname ordering is by code point, so Zed sorts before adams")
    void shouldOrderUppercaseBeforeLowercaseBySurname() throws Exception {
        long adams = createPersonId("Ann", "adams", "1990-01-01", null);
        long zed = createPersonId("Ann", "Zed", "1990-01-01", null);
        long abel = createPersonId("Ann", "Abel", "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(abel, zed, adams);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 Accented letters sort after ASCII letters (no locale collation)")
    void shouldNotApplyLocaleCollationToAccentedSurnames() throws Exception {
        long accented = createPersonId("Ann", "\u00C1bel", "1990-01-01", null);
        long zed = createPersonId("Ann", "Zed", "1990-01-01", null);
        long abel = createPersonId("Ann", "Abel", "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(abel, zed, accented);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 Supplementary-plane characters are ordered by code point, not by UTF-16 unit")
    void shouldOrderSupplementaryCharactersAfterHighBmpCharacters() throws Exception {
        String emoji = new String(Character.toChars(0x1F600));
        String fullwidthTilde = "\uFF5E";
        long supplementary = createPersonId("Ann", emoji, "1990-01-01", null);
        long bmp = createPersonId("Ann", fullwidthTilde, "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(bmp, supplementary);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 A surname that is a prefix of another sorts first")
    void shouldOrderShorterPrefixSurnameFirst() throws Exception {
        long longer = createPersonId("Ann", "Smithson", "1990-01-01", null);
        long shorter = createPersonId("Ann", "Smith", "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(shorter, longer);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 People with the same surname are ordered by name, case-sensitive")
    void shouldOrderByNameWhenSurnamesAreEqual() throws Exception {
        long lowerCase = createPersonId("adam", "Same", "1990-01-01", null);
        long zoe = createPersonId("Zoe", "Same", "1990-01-01", null);
        long ada = createPersonId("Ada", "Same", "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(ada, zoe, lowerCase);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 Surname takes precedence over name")
    void shouldOrderBySurnameBeforeName() throws Exception {
        long zoeAbel = createPersonId("Zoe", "Abel", "1990-01-01", null);
        long adaBaker = createPersonId("Ada", "Baker", "1990-01-01", null);

        assertThat(idsInOrder()).containsExactly(zoeAbel, adaBaker);
    }

    @Test
    @Tag("US-006/AC-02")
    @DisplayName("US-006/AC-02 Identical surname and name are ordered by numeric id (2 before 10)")
    void shouldOrderByNumericIdWhenSurnameAndNameAreEqual() throws Exception {
        List<Long> created = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            created.add(createPersonId("Same", "Same", "1990-01-01", null));
        }

        List<Long> ids = idsInOrder();

        assertThat(ids).hasSize(12).isSorted();
        assertThat(ids).containsExactlyInAnyOrderElementsOf(created);
    }

    @Test
    @Tag("US-006/AC-03")
    @DisplayName("US-006/AC-03 An empty catalogue returns 200 and []")
    void shouldReturnEmptyArrayWhenNoPeopleExist() throws Exception {
        expectJson(get("/people", registered()), 200)
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @Tag("US-006/AC-04")
    @DisplayName("US-006/AC-04 A known date of death is an ISO-8601 date string")
    void shouldReturnKnownDateOfDeathAsIsoDate() throws Exception {
        createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        expectJson(get("/people", registered()), 200)
                .andExpect(jsonPath("$[0].dateOfDeath").value("1852-11-27"));
    }

    @Test
    @Tag("US-006/AC-05")
    @DisplayName("US-006/AC-05 An unknown date of death is present with the value null")
    void shouldReturnUnknownDateOfDeathAsExplicitNull() throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);
        createPersonId("Alan", "Turing", "1912-06-23", null);

        List<Map<String, Object>> people = asList(expectJson(get("/people", registered()), 200));

        assertThat(people).hasSize(2).allSatisfy(p -> {
            assertThat(p).containsKey("dateOfDeath");
            assertThat(p.get("dateOfDeath")).isNull();
        });
    }

    @Test
    @Tag("US-006/AC-06")
    @DisplayName("US-006/AC-06 OSMDbAdmin without Registered gets the same list as Registered")
    void shouldListForAdminWithTheSameContentAsRegistered() throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);
        createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");

        String asAdmin = text(expectJson(get("/people", admin()), 200));
        String asRegistered = text(expectJson(get("/people", registered()), 200));

        assertThat(asAdmin).isEqualTo(asRegistered);
        assertThat(listAs(admin())).hasSize(2);
    }

    @Test
    @Tag("US-006/AC-07")
    @DisplayName("US-006/AC-07 Anonymous gets 401 UNAUTHENTICATED")
    void shouldRejectAnonymousList() throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);

        expectError(get("/people", null), 401, "UNAUTHENTICATED");
    }

    @Test
    @Tag("US-006/AC-08")
    @DisplayName("US-006/AC-08 A session with an unrelated role gets 403 FORBIDDEN")
    void shouldRejectListForUnrelatedRole() throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);

        expectError(get("/people", otherRole()), 403, "FORBIDDEN");
    }

    @Test
    @Tag("US-006/AC-08")
    @DisplayName("US-006/AC-08 A session without any role gets 403 FORBIDDEN")
    void shouldRejectListForSessionWithoutRoles() throws Exception {
        expectError(get("/people", noRole()), 403, "FORBIDDEN");
    }

    @Test
    @Tag("US-006/AC-09")
    @DisplayName("US-006/AC-09 Every list item can be opened by id with the same representation")
    void shouldReturnTheSamePersonByIdAsInTheList() throws Exception {
        createPersonId("Grace", "Murray", "1980-05-17", null);
        createPersonId("Ada", "Lovelace", "1815-12-10", "1852-11-27");
        createPersonId("Alan", "Turing", "1912-06-23", null);

        List<Map<String, Object>> people = listAs(registered());

        assertThat(people).hasSize(3);
        for (Map<String, Object> item : people) {
            Map<String, Object> single = asMap(expectJson(get("/people/{id}", registered(), idOf(item)), 200));
            assertThat(single).isEqualTo(item);
        }
    }
}
