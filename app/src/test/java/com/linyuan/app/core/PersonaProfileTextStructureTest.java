package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r409：人格档案展示/清除文案改走 PersonaActionText。 */
public class PersonaProfileTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/PersonaActionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesPersonaProfileTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL);
        assertTrue(src.contains("h.setText(com.linyuan.app.core.PersonaActionText.profileTitle());"));
        assertTrue(src.contains("copy.setText(com.linyuan.app.core.PersonaActionText.copyAllButton());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.copiedToClipboard());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.noProfile());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.PersonaActionText.profileCleared());"));

        assertFalse(src.contains("h.setText(\"我的人格档案（四层结构）\");"));
        assertFalse(src.contains("copy.setText(\"复制全文\");"));
        assertFalse(src.contains("toast(\"已复制到剪贴板\");"));
        assertFalse(src.contains("toast(\"还没有档案\");"));
        assertFalse(src.contains("toast(\"档案已清除\");"));
    }

    @Test
    public void helperOwnsPersonaProfileTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String profileTitle()"));
        assertTrue(src.contains("public static String copyAllButton()"));
        assertTrue(src.contains("public static String copiedToClipboard()"));
        assertTrue(src.contains("public static String noProfile()"));
        assertTrue(src.contains("public static String profileCleared()"));
        assertTrue(src.contains("我的人格档案"));
        assertTrue(src.contains("档案已清除"));
        assertFalse(src.contains("import android."));
    }
}