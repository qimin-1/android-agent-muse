package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r408：导航与对话切换提示改走 NavigationText。 */
public class NavigationTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/NavigationText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesNavigationTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.NavigationText.conversationStatus(no));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.NavigationText.switchedConversation(no));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.NavigationText.docsOpenFailed());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.NavigationText.galleryOpenFailed());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.NavigationText.perceptionOpenFailed(t.getMessage()));"));
        assertTrue(src.contains("headerTitle.setText(com.linyuan.app.core.NavigationText.docsLibraryTitle());"));
        assertTrue(src.contains("settingsBackTitle.setText(com.linyuan.app.core.NavigationText.settingsTitle());"));
        assertTrue(src.contains("headerTitle.setText(com.linyuan.app.core.NavigationText.tabTitle(tab));"));
        assertTrue(src.contains("headerTitle.setText(com.linyuan.app.core.NavigationText.memoryLibraryTitle());"));
        assertTrue(src.contains("headerTitle.setText(com.linyuan.app.core.NavigationText.galleryTitle());"));

        assertFalse(src.contains("statusText.setText(\"对话\" + no);"));
        assertFalse(src.contains("toast(\"已切换到对话\" + no);"));
        assertFalse(src.contains("\"文档库界面打开失败\""));
        assertFalse(src.contains("\"画廊界面打开失败\""));
        assertFalse(src.contains("\"感知树打开失败：\" + t.getMessage()"));
        assertFalse(src.contains("headerTitle.setText(\"文档库\")"));
        assertFalse(src.contains("settingsBackTitle.setText(\"设置\")"));
        assertFalse(src.contains("tab == 0 ? \"lin渊\" : \"设置\""));
        assertFalse(src.contains("setText(\"记忆库\")"));
        assertFalse(src.contains("setText(\"画廊\")"));
    }

    @Test
    public void helperOwnsNavigationTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String conversationStatus(int conversationNo)"));
        assertTrue(src.contains("public static String switchedConversation(int conversationNo)"));
        assertTrue(src.contains("public static String docsOpenFailed()"));
        assertTrue(src.contains("public static String galleryOpenFailed()"));
        assertTrue(src.contains("public static String perceptionOpenFailed(String message)"));
        assertTrue(src.contains("public static String homeTitle()"));
        assertTrue(src.contains("public static String settingsTitle()"));
        assertTrue(src.contains("public static String tabTitle(int tab)"));
        assertTrue(src.contains("public static String docsLibraryTitle()"));
        assertTrue(src.contains("public static String memoryLibraryTitle()"));
        assertTrue(src.contains("public static String galleryTitle()"));
        assertTrue(src.contains("感知树打开失败"));
        assertFalse(src.contains("import android."));
    }
}