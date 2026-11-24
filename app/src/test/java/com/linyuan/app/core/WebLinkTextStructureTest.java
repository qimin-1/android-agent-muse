package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r402：网页链接列表文案改走 WebLinkText。 */
public class WebLinkTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r637/r638 起打开链接失败提示在 IslandBridge，网页标签页在 PlusWebLinksPage。 */
    private static final Path PAGE = Path.of("src/main/java/com/linyuan/app/ui/PlusWebLinksPage.java");
    private static final Path BRIDGE = Path.of("src/main/java/com/linyuan/app/ui/IslandBridge.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/WebLinkText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesWebLinkTexts() throws IOException {
        String src = read(ACTIVITY);
        String page = read(PAGE);
        assertTrue(page.contains("empty.setText(WebLinkText.emptyHint());"));
        assertTrue(page.contains("row.setText(WebLinkText.row(w.title));"));
        assertTrue(page.contains("hint.setText(WebLinkText.footerHint());"));
        assertTrue(read(BRIDGE).contains("host.toast(WebLinkText.openFailed(e.getMessage()));"));
        assertFalse(src.contains("\"还没有。把你的网页地址发给我，我就加到这里。\""));
        assertFalse(src.contains("🌐 \" + w.title"));
        assertFalse(src.contains("\"长按可改名或删除 · 发给助手就能继续加\""));
        assertFalse(src.contains("\"无法打开链接：\" + e.getMessage()"));
    }

    @Test
    public void helperOwnsWebLinkTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String emptyHint()"));
        assertTrue(src.contains("public static String row(String title)"));
        assertTrue(src.contains("public static String footerHint()"));
        assertTrue(src.contains("public static String openFailed(String message)"));
        assertTrue(src.contains("长按可改名或删除"));
        assertTrue(src.contains("无法打开链接："));
        assertFalse(src.contains("import android."));
    }
}