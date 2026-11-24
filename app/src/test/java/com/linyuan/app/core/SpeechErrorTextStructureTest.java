package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r355 responsibility extraction: MainActivity must delegate the
 * speech error mapping to SpeechErrorText and keep no inline copy.
 */
public class SpeechErrorTextStructureTest {

    /** r639 起识别错误映射的消费方在 VoiceInputFlow。 */
    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
    private static final Path TEXT =
            Path.of("src/main/java/com/linyuan/app/core/SpeechErrorText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesToTheHelper() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("private String speechErrorText(int error) {"));
        assertTrue(src.contains("SpeechErrorText.describe(error)"));
        assertFalse(src.contains("语音识别网络失败，可改用文字输入"));
        assertFalse(src.contains("录音失败，请检查麦克风"));
        assertFalse(src.contains("语音服务正忙，请稍后再试"));
        assertFalse(src.contains("语音识别出错，代码 "));
    }

    @Test
    public void helperOwnsEveryCaseAndTheDefaultBranch() throws IOException {
        String src = read(TEXT);
        assertTrue(src.contains("public static String describe(int error)"));
        assertTrue(src.contains("switch (error)"));
        assertTrue(src.contains("ERROR_INSUFFICIENT_PERMISSIONS"));
        assertTrue(src.contains("ERROR_NETWORK"));
        assertTrue(src.contains("ERROR_AUDIO"));
        assertTrue(src.contains("ERROR_SPEECH_TIMEOUT"));
        assertTrue(src.contains("ERROR_RECOGNIZER_BUSY"));
        assertTrue(src.contains("ERROR_NO_MATCH"));
        assertTrue(src.contains("\"语音识别出错，代码 \" + error"));
    }
}