package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r364 extraction: MainActivity must delegate model membership to the
 * pure helper, and the helper must own the trim/null/case rules.
 */
public class ModelMatchStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PROVIDER = Path.of("src/main/java/com/linyuan/app/ProviderWiring.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/ModelMatch.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineLoop() throws IOException {
        String src = read(ACTIVITY) + read(PROVIDER);
        assertTrue(src.contains("ModelMatch.contains(models, m)"));
        assertFalse(src.contains("for (String x : models)"));
        assertFalse(src.contains("x.trim().equalsIgnoreCase(m.trim())"));
    }

    @Test
    public void helperOwnsTheMembershipRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static boolean contains(List<String> models, String wanted)"));
        assertTrue(src.contains("models == null"));
        assertTrue(src.contains("wanted.trim().isEmpty()"));
        assertTrue(src.contains("model != null"));
        assertTrue(src.contains("equalsIgnoreCase(wanted.trim())"));
        assertFalse(src.contains("import android."));
    }
}