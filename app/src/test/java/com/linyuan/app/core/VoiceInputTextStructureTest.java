package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r403：语音输入状态文案改走 VoiceInputText。 */
public class VoiceInputTextStructureTest {

    /** r639 起语音输入文案多数在 VoiceInputFlow（宿主还留一处）。 */
    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
    private static final Path HOST = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/VoiceInputText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesVoiceInputTexts() throws IOException {
        String src = read(ACTIVITY);
        assertEquals(3, count(src, "VoiceInputText.listening()"));
        assertEquals(1, count(read(HOST), "com.linyuan.app.core.VoiceInputText.listening()"));
        assertTrue(src.contains("host.status().setText(VoiceInputText.stopped());"));
        assertTrue(src.contains("host.liveTranscript().setText(VoiceInputText.noMatchRetry());"));
        assertTrue(src.contains("host.liveTranscript().setText(VoiceInputText.transcribing());"));
        assertTrue(src.contains("host.toast(VoiceInputText.noText());"));
        assertTrue(src.contains("host.toast(VoiceInputText.transcribeFailed(e.getMessage()));"));
        assertTrue(src.contains("host.liveTranscript().setText(VoiceInputText.transcribeFailedStatus());"));
        assertTrue(src.contains("host.toast(VoiceInputText.startFailed(e.getMessage()));"));
        assertTrue(src.contains("host.toast(VoiceInputText.imeOnly());"));
        assertFalse(src.contains("statusText.setText(\"正在听…\");"));
        assertFalse(src.contains("liveTranscript.setText(\"正在听…\");"));
        assertFalse(src.contains("statusText.setText(\"语音已停止\");"));
        assertFalse(src.contains("liveTranscript.setText(\"没有听清，请再试一次\");"));
        assertFalse(src.contains("liveTranscript.setText(\"正在转写…\");"));
        assertFalse(src.contains("toast(\"没有识别到文字\");"));
        assertFalse(src.contains("\"云端转写失败：\" + e.getMessage()"));
        assertFalse(src.contains("liveTranscript.setText(\"转写失败\");"));
        assertFalse(src.contains("\"无法启动语音识别：\" + e.getMessage()"));
        assertFalse(src.contains("\"语音转文字由输入法支持，无需 App 内录音\""));
    }

    @Test
    public void helperOwnsVoiceInputTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String listening()"));
        assertTrue(src.contains("public static String stopped()"));
        assertTrue(src.contains("public static String noMatchRetry()"));
        assertTrue(src.contains("public static String transcribing()"));
        assertTrue(src.contains("public static String noText()"));
        assertTrue(src.contains("public static String transcribeFailed(String message)"));
        assertTrue(src.contains("public static String transcribeFailedStatus()"));
        assertTrue(src.contains("public static String startFailed(String message)"));
        assertTrue(src.contains("public static String imeOnly()"));
        assertTrue(src.contains("语音已停止"));
        assertTrue(src.contains("语音转文字由输入法支持"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}