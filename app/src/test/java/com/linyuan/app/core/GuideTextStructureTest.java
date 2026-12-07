package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r449：引导与降级提示改走 GuideText。 */
public class GuideTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path ASSIST = Path.of("src/main/java/com/linyuan/app/AssistantSupport.java");
    private static final Path IME_DIALOG =
            Path.of("src/main/java/com/linyuan/app/ui/ImeChannelDialog.java");
    /** L-011：窗口层（横幅/信息卡/提示词预览）外提到 UiChromePanel。 */
    private static final Path CHROME = Path.of("src/main/java/com/linyuan/app/UiChromePanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/GuideText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesGuideTexts() throws IOException {
        String src = read(ACTIVITY) + read(CHROME) + read(ASSIST);
        assertEquals(1, count(src, "return com.linyuan.app.core.GuideText.sha1Unavailable();"));
        assertEquals(1, count(src,
                "return com.linyuan.app.core.GuideText.previewFailed(e.getMessage());"));
        assertEquals(1, count(src,
                ".put(\"error\", com.linyuan.app.core.GuideText.noSuchSubagent(who, names))"
                        + ".toString();"));
        assertEquals(1, count(src,
                "return com.linyuan.app.core.GuideText.subagentMissingErrorJson();"));
        assertEquals(1, count(src,
                "return com.linyuan.app.core.GuideText.statsFailed(t.getMessage());"));
        assertEquals(1, count(read(IME_DIALOG),
                "com.linyuan.app.core.GuideText.batteryOptimizationHint(),"));

        assertFalse(src.contains("\"（读取失败，可在电脑上执行 apksigner verify --print-certs 查看）\""));
        assertFalse(src.contains("\"（生成预览失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"没有叫「\" + who"));
        assertFalse(src.contains("\"没有这个子智能体\""));
        assertFalse(src.contains("\"统计没跑起来：\" + t.getMessage()"));
        assertFalse(src.contains("\"请手动到 设置→电池→应用耗电管理"));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String sha1Unavailable()"));
        assertTrue(src.contains("public static String previewFailed(String message)"));
        assertTrue(src.contains("public static String noSuchSubagent(String who, String names)"));
        assertTrue(src.contains("public static String subagentMissingErrorJson()"));
        assertTrue(src.contains("public static String statsFailed(String message)"));
        assertTrue(src.contains("public static String batteryOptimizationHint()"));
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