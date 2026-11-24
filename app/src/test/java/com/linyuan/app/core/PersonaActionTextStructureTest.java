package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r401：人格蒸馏与档案提示改走 PersonaActionText。 */
public class PersonaActionTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/PersonaActionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesPersonaActionTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL);
        assertTrue(src.contains("com.linyuan.app.core.PersonaActionText.distilling()"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.start());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.tooFew())"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.done(pc, gc))"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.failed(err))"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.noProfilePrompt());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.autoDistill(checked));"));
        assertFalse(src.contains("\"正在蒸馏中…\""));
        assertFalse(src.contains("\"开始蒸馏（分析你的所有对话）…\""));
        assertFalse(src.contains("\"对话太少（少于 5 条）"));
        assertFalse(src.contains("\"蒸馏完成（分析了 \" + pc"));
        assertFalse(src.contains("\"蒸馏失败：\" + err"));
        assertFalse(src.contains("\"还没有人格档案，先点「立即蒸馏」\""));
        assertFalse(src.contains("\"已开启自动蒸馏\""));
        assertFalse(src.contains("\"已关闭自动蒸馏\""));
    }

    @Test
    public void helperOwnsPersonaActionTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String distilling()"));
        assertTrue(src.contains("public static String start()"));
        assertTrue(src.contains("public static String tooFew()"));
        assertTrue(src.contains("public static String done(int privateCount, int groupCount)"));
        assertTrue(src.contains("public static String failed(String err)"));
        assertTrue(src.contains("public static String noProfilePrompt()"));
        assertTrue(src.contains("public static String autoDistill(boolean enabled)"));
        assertTrue(src.contains("正在蒸馏中…"));
        assertTrue(src.contains("蒸馏失败："));
        assertFalse(src.contains("import android."));
    }
}