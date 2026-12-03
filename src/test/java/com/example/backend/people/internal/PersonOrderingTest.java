package com.example.backend.people.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Unit tests of the list ordering; no Spring context. */
class PersonOrderingTest {

    @Test
    @Tag("US-006/AC-02")
    void shouldCompareTextByCodePointCaseSensitive() {
        assertThat(PersonOrdering.compareCodePoints("Zed", "adams")).isNegative();
        assertThat(PersonOrdering.compareCodePoints("B", "a")).isNegative();
        assertThat(PersonOrdering.compareCodePoints("abc", "abcd")).isNegative();
        assertThat(PersonOrdering.compareCodePoints("abc", "abc")).isZero();
        assertThat(PersonOrdering.compareCodePoints("\u00E9", "f")).isPositive();
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldOrderSupplementaryCodePointsAfterHigherBasicOnesUnlikeUtf16Order() {
        String bmpHigh = "\uFF5E";
        String emoji = "\uD83D\uDE00";

        assertThat(bmpHigh.compareTo(emoji)).isPositive(); // UTF-16 order, what must not be used
        assertThat(PersonOrdering.compareCodePoints(bmpHigh, emoji)).isNegative();
    }

    @Test
    @Tag("US-006/AC-02")
    void shouldBreakTiesBySurnameThenNameThenNumericId() {
        PersonEntity a10 = entity(10, "Ann", "Same");
        PersonEntity a9 = entity(9, "Ann", "Same");
        PersonEntity b1 = entity(1, "Bob", "Same");
        PersonEntity c = entity(2, "Zoe", "Alpha");

        List<PersonEntity> sorted = List.of(a10, b1, c, a9).stream().sorted(PersonOrdering.BY_SURNAME_NAME_ID).toList();

        assertThat(sorted).containsExactly(c, a9, a10, b1);
    }

    private static PersonEntity entity(long id, String name, String surname) {
        PersonEntity entity = PersonEntity.from(new com.example.contracts.people.PersonInput(name, surname,
            java.time.LocalDate.of(1980, 1, 1)));
        org.springframework.test.util.ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
