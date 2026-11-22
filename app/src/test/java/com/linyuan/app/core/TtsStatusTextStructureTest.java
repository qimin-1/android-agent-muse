package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r397：TTS 播报状态行文案改走 TtsStatusText。 */
public class TtsStatusTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/TtsStatusText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesTtsStatusTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.playing());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.saveDone());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.replayDone());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.answerDone());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.error(true));"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.TtsStatusText.error(false));"));
        assertFalse(src.contains("statusText.setText(\"正在播放回答\");"));
        assertFalse(src.contains("statusText.setText(\"回答已保存，可随时播放\");"));
        assertFalse(src.contains("statusText.setText(\"回答完成\");"));
        assertFalse(src.contains("statusText.setText(\"语音保存失败，仍可重播文字\");"));
        assertFalse(src.contains("statusText.setText(\"语音播放失败\");"));
    }

    @Test
    public void helperOwnsTtsStatusTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String playing()"));
        assertTrue(src.contains("public static String saveDone()"));
        assertTrue(src.contains("public static String replayDone()"));
        assertTrue(src.contains("public static String answerDone()"));
        assertTrue(src.contains("public static String error(boolean save)"));
        assertTrue(src.contains("语音保存失败，仍可重播文字"));
        assertTrue(src.contains("语音播放失败"));
        assertFalse(src.contains("import android."));
    }
}