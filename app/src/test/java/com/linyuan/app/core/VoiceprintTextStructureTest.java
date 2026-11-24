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
    private static final Path PANEL =
            Path.of("src/main/java/com/linyuan/app/VoiceprintPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/VoiceprintText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesVoiceprintText() throws IOException {
        // L-011：采集流程外提到 VoiceprintPanel，两处合起来看。
        String src = read(ACTIVITY) + read(PANEL);
        assertTrue(src.contains("VoiceprintText.statusLabel(en, a.settings.voiceprintThreshold)"));
        assertTrue(src.contains("VoiceprintText.recordingButton()"));
        assertTrue(src.contains("VoiceprintText.capturePrompt(enroll)"));
        assertTrue(src.contains("VoiceprintText.qualityHint(minSim)"));
        assertTrue(src.contains("VoiceprintText.enrollDone(n, thr, quality)"));
        assertFalse(src.contains("已注册 ✅（阈值 "));
        assertFalse(src.contains("注册需录 3 句话"));
        assertFalse(src.contains("开始录音… 说一句话"));
        assertFalse(src.contains("注册质量良好"));
        assertTrue(src.contains("VoiceprintText.analyzeTimeoutMessage()"));
        assertTrue(src.contains("VoiceprintText.processingFailed(e.getMessage())"));
        assertTrue(src.contains("VoiceprintText.matchResult("));
        assertTrue(src.contains("VoiceprintText.noSpeech()"));
        assertTrue(src.contains("VoiceprintText.noSamples()"));
        assertFalse(src.contains("声纹分析超时（模型可能仍在加载"));
        assertFalse(src.contains("声纹处理失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"匹配度 \" + Math.round(sim * 100)"));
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
        assertTrue(src.contains("public static String analyzeTimeoutMessage()"));
        assertTrue(src.contains("public static String processingFailed(String message)"));
        assertTrue(src.contains("public static String matchResult(int percent, boolean ok, "
                + "double threshold)"));
        assertTrue(src.contains("public static String noSpeech()"));
        assertTrue(src.contains("public static String noSamples()"));
        assertFalse(src.contains("import android."));
    }
}