package com.example.backend.people.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.contracts.people.Person;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Unit tests of the list ordering (US-006 AC-02): code point order, case-sensitive, no collation, numeric id. */
class PersonOrderingTest {

    private static Person person(long id, String name, String surname) {
        return new Person(id, name, surname, LocalDate.of(1990, 1, 1), null);
    }

    private static List<Long> orderedIds(Person... people) {
        return List.of(people).stream().sorted(PersonService.LIST_ORDER).map(Person::getId).toList();
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldSortUppercaseBeforeLowercase() {
        assertThat(orderedIds(person(1, "A", "adams"), person(2, "A", "Zed"))).containsExactly(2L, 1L);
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldSortByNameWhenSurnamesAreEqualAndThenByNumericId() {
        assertThat(orderedIds(person(10, "A", "S"), person(9, "A", "S"), person(3, "B", "S"), person(1, "a", "S")))
                .containsExactly(9L, 10L, 3L, 1L);
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldCompareByCodePointNotByUtf16Unit() {
        String bmpAboveSurrogates = "\uFF5E"; // U+FF5E
        String supplementary = "\uD83D\uDE00"; // U+1F600, UTF-16 starts with 0xD83D < 0xFF5E

        assertThat(supplementary.compareTo(bmpAboveSurrogates)).isNegative(); // UTF-16 order would be wrong
        assertThat(PersonService.BY_CODE_POINT.compare(supplementary, bmpAboveSurrogates)).isPositive();
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldNotUseLocaleCollation() {
        // a locale collator would place "\u00C9" next to "E"; code point order places it after "Z" and "z"
        assertThat(PersonService.BY_CODE_POINT.compare("\u00C9", "Z")).isPositive();
        assertThat(PersonService.BY_CODE_POINT.compare("\u00C9", "z")).isPositive();
        assertThat(PersonService.BY_CODE_POINT.compare("ab", "abc")).isNegative();
        assertThat(PersonService.BY_CODE_POINT.compare("", "a")).isNegative();
        assertThat(PersonService.BY_CODE_POINT.compare("same", "same")).isZero();
    }
}
