package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r363 extraction: MainActivity must delegate base URL normalization
 * and the helper must own the trimming and trailing-slash rule.
 */
public class BaseUrlTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PROVIDER = Path.of("src/main/java/com/linyuan/app/ProviderWiring.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/BaseUrlText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineLoop() throws IOException {
        String src = read(ACTIVITY) + read(PROVIDER);
        assertTrue(src.contains("BaseUrlText.normalize(u)"));
        assertFalse(src.contains("while (s.endsWith(\"/\"))"));
        assertFalse(src.contains("String s = u.trim();"));
    }

    @Test
    public void helperOwnsTheNormalizationRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String normalize(String url)"));
        assertTrue(src.contains("url.trim()"));
        assertTrue(src.contains("while (trimmed.endsWith(\"/\"))"));
        assertTrue(src.contains("trimmed.substring(0, trimmed.length() - 1)"));
        assertFalse(src.contains("import android."));
    }
}