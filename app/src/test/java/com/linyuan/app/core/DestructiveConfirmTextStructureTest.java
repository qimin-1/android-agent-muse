package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r417：破坏性操作确认文案改走 DestructiveConfirmText。 */
public class DestructiveConfirmTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path MISC = Path.of("src/main/java/com/linyuan/app/MiscOps.java");
    /** r636 起点位录制的删除确认在 TapRecordingSession。 */
    private static final Path SESSION =
            Path.of("src/main/java/com/linyuan/app/tools/TapRecordingSession.java");
    private static final Path PANEL =
            Path.of("src/main/java/com/linyuan/app/VoiceprintPanel.java");
    private static final Path PERSONA =
            Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/DestructiveConfirmText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesDestructiveConfirmTexts() throws IOException {
        // L-011：声纹清除确认外提到 VoiceprintPanel，两处合起来看。
        String src = read(ACTIVITY) + read(PANEL) + read(PERSONA) + read(MISC);
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.voiceprintClearTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.voiceprintClearBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.clearButton(), true, () -> {"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.personaClearTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.personaClearBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.clearAllTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.clearAllBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.DestructiveConfirmText.clearAllButton(), true,"));
        assertTrue(src.contains("toast(com.linyuan.app.core.DestructiveConfirmText.clearedAll());"));
        assertEquals(1, count(src, "com.linyuan.app.core.DestructiveConfirmText.deleteButton()"));
        assertEquals(1, count(read(SESSION), "DestructiveConfirmText.deleteButton()"));

        assertFalse(src.contains("\"清除声纹？\""));
        assertFalse(src.contains("\"清空数据\""));
        assertFalse(src.contains("\"清除人格档案\""));
        assertFalse(src.contains("只认你的声音"));
        assertFalse(src.contains("将删除全部通话记录"));
        assertFalse(src.contains("\"将清除已蒸馏出的人格档案"));
        assertFalse(src.contains("toast(\"已清空\");"));
    }

    @Test
    public void helperOwnsDestructiveConfirmTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String clearAllTitle()"));
        assertTrue(src.contains("public static String clearAllBody()"));
        assertTrue(src.contains("public static String clearAllButton()"));
        assertTrue(src.contains("public static String clearedAll()"));
        assertTrue(src.contains("public static String voiceprintClearTitle()"));
        assertTrue(src.contains("public static String voiceprintClearBody()"));
        assertTrue(src.contains("public static String personaClearTitle()"));
        assertTrue(src.contains("public static String personaClearBody()"));
        assertTrue(src.contains("public static String clearButton()"));
        assertTrue(src.contains("public static String deleteButton()"));
        assertTrue(src.contains("无法恢复"));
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