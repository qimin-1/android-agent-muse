package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r405：打字通道授权/切回/测试反馈改走 ImeChannelText。 */
public class ImeChannelTextFeedbackStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/ui/ImeChannelDialog.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ImeChannelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesFeedbackTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.grantedRetry());"));
        assertTrue(src.contains("com.linyuan.app.core.ImeChannelText.grantDialogTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.ImeChannelText.grantDialogBody(cmd),"));
        assertTrue(src.contains("com.linyuan.app.core.ImeChannelText.copyButton(), false,"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.copiedCommand());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.restoreOn());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.restoreOff());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.switchedBack(saved));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.noSavedIme());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.switchBackFailed());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.notEnabled());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.testHint());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ImeChannelText.testResult(r)));"));

        assertFalse(src.contains("\"✅ 已拿到权限，现在可以全自动切换输入法了\""));
        assertFalse(src.contains("\"还缺一个系统级权限\""));
        assertFalse(src.contains("\"已复制，粘到电脑终端执行\""));
        assertFalse(src.contains("\"已设为：打完自动切回你的输入法\""));
        assertFalse(src.contains("\"已设为：打完保留打字通道"));
        assertFalse(src.contains("\"已切回你的输入法\""));
        assertFalse(src.contains("\"没记录过你原来的输入法"));
        assertFalse(src.contains("\"自动切回没成功"));
        assertFalse(src.contains("\"打字通道还没启用"));
        assertFalse(src.contains("\"3 秒内请点到任意输入框"));
        assertFalse(src.contains("\"测试成功：字已经打进那个输入框了"));
        assertFalse(src.contains("\"没打进去：\""));
    }

    @Test
    public void helperOwnsFeedbackTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String grantedRetry()"));
        assertTrue(src.contains("public static String grantDialogTitle()"));
        assertTrue(src.contains("public static String grantDialogBody(String command)"));
        assertTrue(src.contains("public static String copyButton()"));
        assertTrue(src.contains("public static String copiedCommand()"));
        assertTrue(src.contains("public static String restoreOn()"));
        assertTrue(src.contains("public static String restoreOff()"));
        assertTrue(src.contains("public static String switchedBack(String savedIme)"));
        assertTrue(src.contains("public static String noSavedIme()"));
        assertTrue(src.contains("public static String switchBackFailed()"));
        assertTrue(src.contains("public static String notEnabled()"));
        assertTrue(src.contains("public static String testHint()"));
        assertTrue(src.contains("public static String testResult(String rawResult)"));
        assertTrue(src.contains("只有 success:true 算成功"));
        assertFalse(src.contains("import android."));
    }
}