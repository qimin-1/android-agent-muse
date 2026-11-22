package com.linyuan.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the responsibility extraction: MainActivity must delegate the
 * historical-search backfill to the pure core helper, and the JSON parsing /
 * rendering must live in that helper.
 */
public class SearchBackfillStructureTest {

    private static final Path MAIN =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SearchBackfill.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void mainActivityDelegatesToHelper() throws IOException {
        String src = read(MAIN);
        assertTrue(src.contains("import com.linyuan.app.core.SearchBackfill;"));
        assertTrue(src.contains("private String buildSearchBackfill(String reply) {"));
        assertTrue(src.contains("return SearchBackfill.build(reply, lastSearchSessionResults);"));
        assertFalse(src.contains("JSONObject snap = new JSONObject(lastSearchSessionResults);"));
    }

    @Test
    public void helperOwnsTheRenderingRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String build(String reply, String lastSearchSessionResults)"));
        assertTrue(src.contains("private static boolean refersToPast(String reply)"));
        assertTrue(src.contains("private static boolean hasContentHit(JSONArray results, String reply)"));
        assertTrue(src.contains("private static String render(JSONArray results)"));
        assertTrue(src.contains("📎 历史对话回忆"));
        assertTrue(src.contains("shown < 3"));
        assertTrue(src.contains("text.startsWith(\"📎\")"));
    }
}