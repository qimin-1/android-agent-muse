package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r418：外部动作失败提示改走 ExternalActionText。 */
public class ExternalActionTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PHONE = Path.of("src/main/java/com/linyuan/app/PhoneToolHosts.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ExternalActionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesExternalActionTexts() throws IOException {
        String src = read(ACTIVITY) + read(PHONE);
        assertTrue(src.contains("toast(com.linyuan.app.core.ExternalActionText.appOpenFailed(e.getMessage()));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ExternalActionText.dialPermissionMissing());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ExternalActionText.dialFailed(e.getMessage()));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ExternalActionText.webUrlMissing());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ExternalActionText.webOpenFailed(t.getMessage()));"));

        assertFalse(src.contains("\"打开应用失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"未授予直接拨号权限，已打开拨号盘，请手动按拨打\""));
        assertFalse(src.contains("\"拨号失败：\" + e.getMessage()"));
        assertFalse(src.contains("\"这个网页没有地址\""));
        assertFalse(src.contains("\"打不开这个网页：\" + t.getMessage()"));
    }

    @Test
    public void helperOwnsExternalActionTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String appOpenFailed(String message)"));
        assertTrue(src.contains("public static String dialPermissionMissing()"));
        assertTrue(src.contains("public static String dialFailed(String message)"));
        assertTrue(src.contains("public static String webUrlMissing()"));
        assertTrue(src.contains("public static String webOpenFailed(String message)"));
        assertTrue(src.contains("未授予直接拨号权限"));
        assertFalse(src.contains("import android."));
    }
}