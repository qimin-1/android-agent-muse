package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r425：模型选择按钮标签改走 ModelButtonText。 */
public class ModelButtonTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ModelButtonText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesModelButtonLabel() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("btn.setText(com.linyuan.app.core.ModelButtonText.label(modelName));"));
        assertFalse(src.contains("\"选择模型  ▾\""));
        assertFalse(src.contains("modelName.trim() + \"  ▾\""));
    }

    @Test
    public void helperOwnsModelButtonLabel() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String label(String modelName)"));
        assertTrue(src.contains("modelName.trim().isEmpty()"));
        assertTrue(src.contains("  ▾"));
        assertFalse(src.contains("import android."));
    }
}