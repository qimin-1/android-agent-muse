package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r366 extraction: MainActivity must delegate the model label, and
 * the helper must own trimming, prefix removal and lowercasing.
 */
public class ModelLabelStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/ModelLabel.java");
    /** r635 起档位按钮的短模型名在 ChatModelPicker。 */
    private static final Path PICKER =
            Path.of("src/main/java/com/linyuan/app/ChatModelPicker.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineRule() throws IOException {
        String src = read(ACTIVITY);
        String picker = read(PICKER);
        assertTrue(picker.contains("ModelLabel.shortName(host.settings().model)"));
        assertFalse(src.contains("lastIndexOf('/')"));
        assertFalse(picker.contains("lastIndexOf('/')"));
        assertFalse(src.contains("\"选模型\""));
        assertTrue(src.contains("? com.linyuan.app.core.ModelLabel.unknownModel() "
                + ": item.model.trim()"));
    }

    @Test
    public void helperOwnsTheLabelRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String shortName(String model)"));
        assertTrue(src.contains("lastIndexOf('/')"));
        assertTrue(src.contains("toLowerCase(Locale.ROOT)"));
        assertTrue(src.contains("\"选模型\""));
        assertTrue(src.contains("public static String unknownModel()"));
        assertFalse(src.contains("import android."));
    }
}