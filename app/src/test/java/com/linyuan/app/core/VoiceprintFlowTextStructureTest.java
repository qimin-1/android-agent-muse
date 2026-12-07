package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r411：声纹录音流程文案改走 VoiceprintText。 */
public class VoiceprintFlowTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：预热已外提到 MiscOps。 */
    private static final Path MISC = Path.of("src/main/java/com/linyuan/app/MiscOps.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/VoiceprintPanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/VoiceprintText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesVoiceprintFlowTexts() throws IOException {
        // L-011：采集流程外提到 VoiceprintPanel，自检那一行仍在 MainActivity，两处合起来看。
        String src = read(ACTIVITY) + "\n" + read(PANEL) + "\n" + read(MISC);
        assertTrue(src.contains("toast(com.linyuan.app.core.VoiceprintText.selfCheckToast(r));"));
        assertTrue(src.contains("vrStatusText.setText(com.linyuan.app.core.VoiceprintText.selfCheckStatus(r));"));
        assertEquals(2, count(src, "toast(com.linyuan.app.core.VoiceprintText.busyRecording());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.VoiceprintText.micPermission());"));
        assertTrue(src.contains("vrStatusText.setText(com.linyuan.app.core.VoiceprintText.listening());"));
        assertTrue(src.contains("vrStatusText.setText(com.linyuan.app.core.VoiceprintText.tooShort());"));
        assertTrue(src.contains("onVrDone(false, com.linyuan.app.core.VoiceprintText.tooShort());"));
        assertTrue(src.contains("vrStatusText.setText(com.linyuan.app.core.VoiceprintText.analyzing());"));
        assertTrue(src.contains("vrStatusText.setText(com.linyuan.app.core.VoiceprintText.enrollProgress("
                + "have, VR_ENROLL_SAMPLES));"));
        assertTrue(src.contains("vrEnrollButton.setText(com.linyuan.app.core.VoiceprintText.enrollButton());"));
        assertTrue(src.contains("vrTestButton.setText(com.linyuan.app.core.VoiceprintText.testButton());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.VoiceprintText.cleared());"));

        assertFalse(src.contains("\"端上声纹自检：\" + r"));
        assertFalse(src.contains("\"自检 \" + r"));
        assertFalse(src.contains("\"正在录音中，请稍候\""));
        assertFalse(src.contains("\"需要先允许麦克风权限\""));
        assertFalse(src.contains("\"正在听… 说完请停一下\""));
        assertFalse(src.contains("\"太短了，请再说一句\""));
        assertFalse(src.contains("\"正在分析声音…\""));
        assertFalse(src.contains("\"句已录好 ✅ 请说第 \""));
        assertFalse(src.contains("\"🎙 注册声纹\""));
        assertFalse(src.contains("\"✔️ 测试\""));
        assertFalse(src.contains("\"声纹已清除\""));
    }

    @Test
    public void helperOwnsVoiceprintFlowTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String selfCheckToast(String result)"));
        assertTrue(src.contains("public static String selfCheckStatus(String result)"));
        assertTrue(src.contains("public static String busyRecording()"));
        assertTrue(src.contains("public static String micPermission()"));
        assertTrue(src.contains("public static String listening()"));
        assertTrue(src.contains("public static String tooShort()"));
        assertTrue(src.contains("public static String analyzing()"));
        assertTrue(src.contains("public static String enrollProgress(int recorded, int total)"));
        assertTrue(src.contains("public static String enrollButton()"));
        assertTrue(src.contains("public static String testButton()"));
        assertTrue(src.contains("public static String cleared()"));
        assertTrue(src.contains("句已录好"));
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