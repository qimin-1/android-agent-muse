package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 打字通道授权/切回/测试反馈文案的行为测试。 */
public class ImeChannelTextFeedbackTest {

    @Test
    public void grantedRetryIsExact() {
        assertEquals("✅ 已拿到权限，现在可以全自动切换输入法了", ImeChannelText.grantedRetry());
    }

    @Test
    public void grantDialogTitleIsExact() {
        assertEquals("还缺一个系统级权限", ImeChannelText.grantDialogTitle());
    }

    @Test
    public void grantDialogBodyKeepsCommandAndSteps() {
        String cmd = "adb shell pm grant com.example.muse android.permission.WRITE_SECURE_SETTINGS";
        String body = ImeChannelText.grantDialogBody(cmd);
        assertEquals("自动切换输入法需要下面这条命令，用电脑执行一次：\n\n" + cmd
                + "\n\n执行完点「重新尝试自动切换授权」。\n\n"
                + "如果提示 SecurityException，先在 开发者选项 打开「USB 调试（安全设置）」，再执行一次。",
                body);
    }

    @Test
    public void copyButtonIsExact() {
        assertEquals("复制命令", ImeChannelText.copyButton());
    }

    @Test
    public void copiedCommandIsExact() {
        assertEquals("已复制，粘到电脑终端执行", ImeChannelText.copiedCommand());
    }

    @Test
    public void restoreOnIsExact() {
        assertEquals("已设为：打完自动切回你的输入法", ImeChannelText.restoreOn());
    }

    @Test
    public void restoreOffIsExact() {
        assertEquals("已设为：打完保留打字通道（你自己打字时需手动切回，面板里有「立即切回」）",
                ImeChannelText.restoreOff());
    }

    @Test
    public void switchedBackWithoutSavedNameHasNoSuffix() {
        assertEquals("已切回你的输入法", ImeChannelText.switchedBack(null));
        assertEquals("已切回你的输入法", ImeChannelText.switchedBack(""));
    }

    @Test
    public void switchedBackAppendsSavedName() {
        assertEquals("已切回你的输入法（com.example.ime）", ImeChannelText.switchedBack("com.example.ime"));
    }

    @Test
    public void noSavedImeIsExact() {
        assertEquals("没记录过你原来的输入法，请到系统设置里手动切换", ImeChannelText.noSavedIme());
    }

    @Test
    public void switchBackFailedIsExact() {
        assertEquals("自动切回没成功（打字通道服务没在运行），请到系统设置里手动切换",
                ImeChannelText.switchBackFailed());
    }

    @Test
    public void notEnabledIsExact() {
        assertEquals("打字通道还没启用，请先点「去开启」在系统里勾选它", ImeChannelText.notEnabled());
    }

    @Test
    public void testHintIsExact() {
        assertEquals("3 秒内请点到任意输入框（微信/备忘录都行），让光标出现…", ImeChannelText.testHint());
    }

    @Test
    public void testResultNullMeansChannelUnavailable() {
        assertEquals("没打进去：通道不可用", ImeChannelText.testResult(null));
    }

    @Test
    public void testResultSuccessIsExact() {
        assertEquals("测试成功：字已经打进那个输入框了 ✅",
                ImeChannelText.testResult("{\"success\":true}"));
    }

    @Test
    public void testResultSuccessInsidePayload() {
        assertEquals("测试成功：字已经打进那个输入框了 ✅",
                ImeChannelText.testResult("{\"success\":true,\"extra\":1}"));
    }

    @Test
    public void testResultFailureKeepsRawText() {
        assertEquals("没打进去：{\"success\":false}",
                ImeChannelText.testResult("{\"success\":false}"));
    }

    @Test
    public void testResultPlainTextKeepsRaw() {
        assertEquals("没打进去：timeout", ImeChannelText.testResult("timeout"));
    }
}