package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r375 extraction: GroupChatManager must delegate id-list parsing
 * and IdSetText must own the split/parse/positive filter.
 */
public class IdSetTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/IdSetText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndDropsInlineParsing() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("IdSetText.parse(idsStr)"));
        assertFalse(src.contains("private java.util.Set<Long> parseIdSet"));
        assertFalse(src.contains("idsStr.split(\",\")"));
        assertFalse(src.contains("Long.parseLong(p.trim())"));
        assertFalse(src.contains("if (v > 0)"));
    }

    @Test
    public void helperOwnsTheCsvRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static Set<Long> parse(String csv)"));
        assertTrue(src.contains("csv.split(\",\")"));
        assertTrue(src.contains("Long.parseLong(part.trim())"));
        assertTrue(src.contains("id > 0"));
        assertFalse(src.contains("import android."));
    }
}