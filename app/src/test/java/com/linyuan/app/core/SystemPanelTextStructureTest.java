package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r414：后台权限与签名信息文案改走 SystemPanelText。 */
public class SystemPanelTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SystemPanelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSystemPanelTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("toast(com.linyuan.app.core.SystemPanelText.backgroundReady());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SystemPanelText.overlayHint());"));
        assertEquals(2, count(src, "toast(com.linyuan.app.core.SystemPanelText.overlayManual());"));
        assertTrue(src.contains("sha.setText(com.linyuan.app.core.SystemPanelText.sha1Block("
                + "fp, getPackageName()));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SystemPanelText.sha1Copied());"));
        assertTrue(src.contains("StyledDialog.confirm(this, "
                + "com.linyuan.app.core.SystemPanelText.overlayConfirmTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.SystemPanelText.overlayConfirmBody(),"));
        assertTrue(src.contains("com.linyuan.app.core.SystemPanelText.overlayConfirmButton(), false, () -> {"));

        assertFalse(src.contains("\"后台运行已就绪（熄屏不中断）\""));
        assertFalse(src.contains("\"请开启「显示在其他应用上层」"));
        assertFalse(src.contains("\"请手动到 设置→应用→lin渊→悬浮窗 开启\""));
        assertFalse(src.contains("\"本机签名 SHA1：\\n\" + fp"));
        assertFalse(src.contains("\"已复制 SHA1\""));
        assertFalse(src.contains("\"开启后台运行\""));
        assertFalse(src.contains("\"需要先允许「显示在其他应用上层」。\""));
        assertFalse(src.contains("\"去开启\", false, () -> {"));
    }

    @Test
    public void helperOwnsSystemPanelTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String backgroundReady()"));
        assertTrue(src.contains("public static String overlayHint()"));
        assertTrue(src.contains("public static String overlayManual()"));
        assertTrue(src.contains("public static String sha1Block(String fingerprint, String packageName)"));
        assertTrue(src.contains("public static String sha1Copied()"));
        assertTrue(src.contains("public static String overlayConfirmTitle()"));
        assertTrue(src.contains("public static String overlayConfirmBody()"));
        assertTrue(src.contains("public static String overlayConfirmButton()"));
        assertTrue(src.contains("本机签名 SHA1"));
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