package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r383：人格档案状态文案改走 PersonaStatusText。 */
public class PersonaStatusTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/PersonaStatusText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineCopy() throws IOException {
        String src = read(ACTIVITY) + read(PANEL).replace("a.settings.", "settings.");
        assertTrue(src.contains("PersonaStatusText.build("));
        assertTrue(src.contains("settings.personaProfile, settings.personaDistilledMsgCount, settings.personaLastDistillAt"));
        assertFalse(src.contains("尚未蒸馏。点「立即蒸馏」"));
        assertFalse(src.contains("档案预览："));
        assertFalse(src.contains("SimpleDateFormat(\"M月d日 HH:mm\""));
    }

    @Test
    public void helperOwnsBothBranches() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String build(String profile, int distilledCount, long lastDistillAt)"));
        assertTrue(src.contains("尚未蒸馏。点「立即蒸馏」"));
        assertTrue(src.contains("已蒸馏 "));
        assertTrue(src.contains("档案预览："));
        assertTrue(src.contains("SimpleDateFormat(\"M月d日 HH:mm\", Locale.CHINA)"));
        assertTrue(src.contains("PREVIEW_CHARS = 200"));
        assertFalse(src.contains("import android."));
    }
}