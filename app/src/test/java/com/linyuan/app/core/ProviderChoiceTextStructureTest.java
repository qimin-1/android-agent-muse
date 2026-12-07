package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r369 extraction: MainActivity must delegate provider row text, and
 * ProviderChoiceText must own the fallback name and subtitle format.
 */
public class ProviderChoiceTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PROVIDER = Path.of("src/main/java/com/linyuan/app/ProviderWiring.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/ProviderChoiceText.java");
    /** r635 起服务商行的副标题在 ChatModelPicker。 */
    private static final Path PICKER =
            Path.of("src/main/java/com/linyuan/app/ChatModelPicker.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineFormat() throws IOException {
        String src = read(ACTIVITY) + read(PROVIDER);
        String picker = read(PICKER);
        assertTrue(src.contains("ProviderChoiceText.name(p.name, p.id)"));
        assertTrue(src.contains("ProviderChoiceText.subtitle(p.baseUrl, p.modelList().size())"));
        assertTrue(picker.contains("ProviderChoiceText.plainSubtitle(p.baseUrl, "
                + "p.modelList().size())"));
        assertTrue(src.contains("? com.linyuan.app.core.ProviderChoiceText.genericName() "
                + ": p.name"));
        assertTrue(src.contains(
                "seed.name = com.linyuan.app.core.ProviderChoiceText.defaultCurrent();"));
        assertFalse(src.contains("\"服务商 \" + p.id"));
        assertFalse(src.contains("\"　·　\" + n"));
    }

    @Test
    public void helperOwnsTheRowText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String name(String name, long id)"));
        assertTrue(src.contains("public static String subtitle(String baseUrl, int modelCount)"));
        assertTrue(src.contains("public static String plainSubtitle(String baseUrl, int modelCount)"));
        assertTrue(src.contains("public static String genericName()"));
        assertTrue(src.contains("public static String defaultCurrent()"));
        assertTrue(src.contains("\"服务商 \" + id"));
        assertTrue(src.contains("\"　·　\" + modelCount + \" 个模型\""));
        assertFalse(src.contains("import android."));
    }
}