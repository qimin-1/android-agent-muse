package com.linyuan.app.core;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure parser for comma-separated positive id lists.
 *
 * <p>Admin tool arguments arrive as strings such as {@code "12, 34,35"}. Blank
 * tokens, non-numeric tokens and non-positive ids are skipped; the rest are
 * collected into a set, so duplicates collapse naturally.
 */
public final class IdSetText {

    private IdSetText() { }

    public static Set<Long> parse(String csv) {
        Set<Long> ids = new HashSet<>();
        if (csv == null || csv.isEmpty()) {
            return ids;
        }
        for (String part : csv.split(",")) {
            try {
                long id = Long.parseLong(part.trim());
                if (id > 0) {
                    ids.add(id);
                }
            } catch (NumberFormatException ignored) {
                // Skip the malformed token and keep parsing the rest.
            }
        }
        return ids;
    }
}