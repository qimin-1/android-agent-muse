package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r376 extraction: MainActivity must delegate tolerant JSON text
 * reads and JsonText must own the null handling.
 */
public class JsonTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path DSH = Path.of("src/main/java/com/linyuan/app/DshBridge.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/JsonText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndDropsInlineRule() throws IOException {
        String src = read(ACTIVITY) + read(DSH);
        assertTrue(src.contains("JsonText.text(obj, key)"));
        assertFalse(src.contains("private static String jsonText"));
        assertFalse(src.contains("\"null\".equals(v)"));
    }

    @Test
    public void helperOwnsTheTolerantRead() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String text(JSONObject o, String key)"));
        assertTrue(src.contains("o.optString(key, \"\")"));
        assertTrue(src.contains("\"null\".equals(v)"));
        assertFalse(src.contains("import android."));
    }
}