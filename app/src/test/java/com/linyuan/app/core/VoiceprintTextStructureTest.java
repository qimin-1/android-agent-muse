package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r390：声纹注册区文案改走 VoiceprintText。 */
public class VoiceprintTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/VoiceprintText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesVoiceprintText() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("VoiceprintText.statusLabel(en, settings.voiceprintThreshold)"));
        assertTrue(src.contains("VoiceprintText.recordingButton()"));
        assertTrue(src.contains("VoiceprintText.capturePrompt(enroll)"));
        assertTrue(src.contains("VoiceprintText.qualityHint(minSim)"));
        assertTrue(src.contains("VoiceprintText.enrollDone(n, thr, quality)"));
        assertFalse(src.contains("已注册 ✅（阈值 "));
        assertFalse(src.contains("注册需录 3 句话"));
        assertFalse(src.contains("开始录音… 说一句话"));
        assertFalse(src.contains("注册质量良好"));
    }

    @Test
    public void helperOwnsAllVoiceprintText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String statusLabel(boolean ready, double threshold)"));
        assertTrue(src.contains("public static String recordingButton()"));
        assertTrue(src.contains("public static String capturePrompt(boolean enroll)"));
        assertTrue(src.contains("public static String qualityHint(double minSimilarity)"));
        assertTrue(src.contains("public static String enrollDone(int samples, double threshold, String quality)"));
        assertTrue(src.contains("已注册 ✅（阈值 "));
        assertTrue(src.contains("注册需录 3 句话"));
        assertTrue(src.contains("注册质量良好"));
        assertFalse(src.contains("import android."));
    }
}