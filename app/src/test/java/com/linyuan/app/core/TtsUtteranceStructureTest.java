package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r374 extraction: MainActivity must delegate utterance ids and
 * TtsUtterance must own the save/replay prefixes and numeric fallback.
 */
public class TtsUtteranceStructureTest {

    /** r639 起 utterance id 的消费方在 VoiceInputFlow。 */
    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/TtsUtterance.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineParsing() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("TtsUtterance.isSave("));
        assertTrue(src.contains("TtsUtterance.isReplay("));
        assertTrue(src.contains("TtsUtterance.messageId("));
        assertFalse(src.contains("private long parseId"));
        assertFalse(src.contains("startsWith(\"save_\")"));
        assertFalse(src.contains("startsWith(\"replay_\")"));
        assertFalse(src.contains("utteranceId.substring(5)"));
    }

    @Test
    public void helperOwnsThePrefixesAndFallback() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static boolean isSave(String utteranceId)"));
        assertTrue(src.contains("public static boolean isReplay(String utteranceId)"));
        assertTrue(src.contains("public static long messageId(String utteranceId)"));
        assertTrue(src.contains("SAVE_PREFIX = \"save_\""));
        assertTrue(src.contains("REPLAY_PREFIX = \"replay_\""));
        assertTrue(src.contains("Long.parseLong("));
        assertTrue(src.contains("return -1;"));
        assertFalse(src.contains("import android."));
    }
}