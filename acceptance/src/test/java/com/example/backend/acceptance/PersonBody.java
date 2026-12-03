package com.example.backend.acceptance;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds raw JSON request bodies; raw fragments let tests send any JSON type for any field. */
final class PersonBody {

    private record Value(String text, boolean quoted) {
    }

    private final Map<String, Value> fields = new LinkedHashMap<>();

    private PersonBody() {
    }

    static PersonBody empty() {
        return new PersonBody();
    }

    static PersonBody valid() {
        return of("Ada", "Lovelace", "1815-12-10", "1852-11-27");
    }

    /** A {@code null} argument is sent as an explicit JSON null. */
    static PersonBody of(String name, String surname, String dateOfBirth, String dateOfDeath) {
        return new PersonBody()
                .str("name", name)
                .str("surname", surname)
                .str("dateOfBirth", dateOfBirth)
                .str("dateOfDeath", dateOfDeath);
    }

    PersonBody str(String field, String value) {
        fields.put(field, value == null ? new Value("null", false) : new Value(value, true));
        return this;
    }

    PersonBody raw(String field, String rawJson) {
        fields.put(field, new Value(rawJson, false));
        return this;
    }

    PersonBody nul(String field) {
        return raw(field, "null");
    }

    PersonBody omit(String field) {
        fields.remove(field);
        return this;
    }

    /** Non-ASCII characters are written as \\uXXXX escapes (surrogate pairs for supplementary characters). */
    String json() {
        return render(true);
    }

    /** Non-ASCII characters are written as-is; the caller must send the string as UTF-8. */
    String jsonUtf8() {
        return render(false);
    }

    private String render(boolean escapeNonAscii) {
        return fields.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":"
                        + (e.getValue().quoted() ? quote(e.getValue().text(), escapeNonAscii) : e.getValue().text()))
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static String quote(String value, boolean escapeNonAscii) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                default -> {
                    if (c < 0x20 || (escapeNonAscii && c > 0x7E)) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
