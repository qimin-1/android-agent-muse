package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r419：点击录制文案改走 TapRecordingText。 */
public class TapRecordingTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/TapRecordingText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesTapRecordingTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.clearTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.clearBody(tapRecorderIds.size()),"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.clearButton(), true, () -> {"));
        assertTrue(src.contains("return fromUi ? com.linyuan.app.core.TapRecordingText.alreadyStopped()"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.notRecording()"));
        assertTrue(src.contains("toast(com.linyuan.app.core.TapRecordingText.stoppedToast(cnt)));"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.overlayOpenFailed(attach.error)"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.overlayNotReady()"));
        assertTrue(src.contains("com.linyuan.app.core.TapRecordingText.overlayNotAttached()"));

        assertFalse(src.contains("\"清空重录？\""));
        assertFalse(src.contains("\"会删掉这次已录的全部 \""));
        assertFalse(src.contains("\"录制已结束\""));
        assertFalse(src.contains("\"还没有在录制\""));
        assertFalse(src.contains("\"录制结束：记了 \""));
        assertFalse(src.contains("\"录制层打开失败：\""));
        assertFalse(src.contains("\"录制层打开失败（界面还没准备好）\""));
        assertFalse(src.contains("\"没能挂上录制层\""));
    }

    @Test
    public void helperOwnsTapRecordingTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String clearTitle()"));
        assertTrue(src.contains("public static String clearBody(int count)"));
        assertTrue(src.contains("public static String clearButton()"));
        assertTrue(src.contains("public static String alreadyStopped()"));
        assertTrue(src.contains("public static String notRecording()"));
        assertTrue(src.contains("public static String stoppedToast(int count)"));
        assertTrue(src.contains("public static String overlayOpenFailed(String detail)"));
        assertTrue(src.contains("public static String overlayNotReady()"));
        assertTrue(src.contains("public static String overlayNotAttached()"));
        assertTrue(src.contains("清空重录"));
        assertFalse(src.contains("import android."));
    }
}