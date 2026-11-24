package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r377 extraction: MainActivity must delegate the speaking rate
 * and TtsRate must own the fallback and clamp.
 */
public class TtsRateStructureTest {

    /** r639 起播报速度的消费方在 VoiceInputFlow。 */
    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/TtsRate.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndDropsInlineParsing() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("TtsRate.of(host.settings().rate)"));
        assertFalse(src.contains("Float.parseFloat(settings.rate)"));
        assertFalse(src.contains("Math.max(0.5f, Math.min(2.0f, rate))"));
    }

    @Test
    public void helperOwnsTheRangeAndFallback() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static float of(String raw)"));
        assertTrue(src.contains("MIN = 0.5f"));
        assertTrue(src.contains("MAX = 2.0f"));
        assertTrue(src.contains("DEFAULT = 1.0f"));
        assertTrue(src.contains("Float.parseFloat("));
        assertTrue(src.contains("Math.max(MIN, Math.min(MAX, rate))"));
        assertFalse(src.contains("import android."));
    }
}