package com.example.backend.people.internal;

import java.util.Comparator;

/**
 * Ordering of the people list: ascending by surname, then name, then id. Text is compared by Unicode code point,
 * case-sensitive, with no locale collation, so the order does not depend on the database (AC US-006/AC-02).
 */
public final class PersonOrdering {

    public static final Comparator<PersonEntity> BY_SURNAME_NAME_ID = Comparator
        .comparing(PersonEntity::getSurname, PersonOrdering::compareCodePoints)
        .thenComparing(PersonEntity::getName, PersonOrdering::compareCodePoints)
        .thenComparingLong(PersonEntity::getId);

    private PersonOrdering() {
    }

    /** Lexicographic comparison by code point (unlike {@link String#compareTo}, which compares UTF-16 units). */
    public static int compareCodePoints(String left, String right) {
        int i = 0;
        int j = 0;
        while (i < left.length() && j < right.length()) {
            int a = left.codePointAt(i);
            int b = right.codePointAt(j);
            if (a != b) {
                return Integer.compare(a, b);
            }
            i += Character.charCount(a);
            j += Character.charCount(b);
        }
        return Integer.compare(left.length() - i, right.length() - j);
    }
}
