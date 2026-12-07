package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r446：反馈文案改走既有 helper（IslandStatusText / VoiceprintText / AiErrorText）。 */
public class FeedbackTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：单聊回合外提到 MainChatRunner。 */
    private static final Path RUNNER = Path.of("src/main/java/com/linyuan/app/MainChatRunner.java");
    /** L-011 起声纹采集流程住在 VoiceprintPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/VoiceprintPanel.java");
    /** r637 起灵动岛推送在 IslandBridge。 */
    private static final Path BRIDGE =
            Path.of("src/main/java/com/linyuan/app/ui/IslandBridge.java");
    private static final Path ISLAND =
            Path.of("src/main/java/com/linyuan/app/core/IslandStatusText.java");
    private static final Path VOICEPRINT =
            Path.of("src/main/java/com/linyuan/app/core/VoiceprintText.java");
    private static final Path AI_ERROR =
            Path.of("src/main/java/com/linyuan/app/core/AiErrorText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesFeedbackTexts() throws IOException {
        // L-011：声纹采集流程外提到 VoiceprintPanel，两处合起来看。
        String src = read(ACTIVITY) + read(PANEL) + read(RUNNER);
        String bridge = read(BRIDGE);
        assertEquals(1, count(src,
                "toast(AiErrorText.localDemoFallback(failure));"));
        assertEquals(1, count(src,
                "v.pushStatus(com.linyuan.app.core.IslandStatusText.navigation(status));"));
        assertEquals(1, count(bridge,
                "v.pushStatus(IslandStatusText.processing());"));
        assertEquals(1, count(src,
                "vrStatusText.setText(com.linyuan.app.core.VoiceprintText.retry(reason));"));

        assertFalse(src.contains("\"AI接口失败，已用本地演示回复：\""));
        assertFalse(src.contains("\"导航：\" + status"));
        assertFalse(src.contains("\"正在处理…\""));
        assertFalse(src.contains("reason + \" 请再试一次\""));
        assertFalse(bridge.contains("\"导航：\" + status"));
        assertFalse(bridge.contains("\"正在处理…\""));
    }

    @Test
    public void helpersOwnFeedbackTexts() throws IOException {
        String island = read(ISLAND);
        assertTrue(island.contains("public static String processing()"));
        assertTrue(island.contains("public static String navigation(String status)"));
        assertTrue(island.contains("return s.isEmpty() ? processing() : s;"));

        String voiceprint = read(VOICEPRINT);
        assertTrue(voiceprint.contains("public static String retry(String reason)"));

        String ai = read(AI_ERROR);
        assertTrue(ai.contains("public static String localDemoFallback(String failure)"));

        assertFalse(island.contains("import android."));
        assertFalse(voiceprint.contains("import android."));
        assertFalse(ai.contains("import android."));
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