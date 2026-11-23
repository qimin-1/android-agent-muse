package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AppControlToolTextTest {

    @Test
    public void callAndPageCopy() {
        assertEquals("已打开语音通话", AppControlToolText.callOpened());
        assertEquals("已挂断电话", AppControlToolText.callEnded());
        assertEquals("已新建对话", AppControlToolText.newChatStarted());
        assertEquals("已打开设置页", AppControlToolText.settingsOpened());
        assertEquals("已回到对话页", AppControlToolText.chatOpened());
        assertEquals("已打开历史对话列表", AppControlToolText.historyOpened());
    }

    @Test
    public void settingsCopy() {
        assertEquals("当前设置：\n", AppControlToolText.currentSettingsPrefix());
        assertEquals("set_setting 需要 key 参数", AppControlToolText.setNeedsKey());
        assertEquals("（空）", AppControlToolText.emptyValue());
        assertEquals("已把 model 改为 deepseek-v4", AppControlToolText.changed("model", "deepseek-v4"));
        assertEquals("已把 model 改为 （空）", AppControlToolText.changed("model", ""));
        assertEquals("不支持的设置项：foo", AppControlToolText.unsupportedKey("foo"));
        assertEquals("未知 app_control 操作", AppControlToolText.unknownAction());
    }

    @Test
    public void imeOnCopy() {
        assertEquals("打字通道还没在系统里启用。请先在 设置→打字通道 里点「去开启」，"
                        + "在系统输入法列表里勾选「lin渊打字通道」",
                AppControlToolText.imeNotEnabled());
        assertEquals("已切到「lin渊打字通道」输入法，并且会一直保持（之后我打字不会再自动切回）。"
                        + "你可以连续让我输入；用完了对我说「切回我的输入法」即可",
                AppControlToolText.imeOnDone());
        assertEquals("切换失败（没有权限或系统拒绝）", AppControlToolText.imeSwitchFailed());
        assertEquals("这台机器没给「自动切换输入法」的权限（系统级，App 申请不到），"
                        + "已帮你弹出输入法选择器，请点「lin渊打字通道」——"
                        + "点完它就会保持住，之后我打字不会再自动切回",
                AppControlToolText.imeNoPermission());
    }

    @Test
    public void imeOffCopy() {
        assertEquals("现在用的不是打字通道了（当前：com.android.inputmethod），无需切换",
                AppControlToolText.imeAlreadyOff("com.android.inputmethod"));
        assertEquals("已切回你的输入法（搜狗输入法）", AppControlToolText.imeBackToUser("搜狗输入法"));
        assertEquals("已切回你的输入法", AppControlToolText.imeBackToUser(""));
        assertEquals("已切回你的输入法", AppControlToolText.imeBackToUser(null));
        assertEquals("没能自动切回：打字通道服务当前不在运行。"
                        + "请到系统设置→输入法 里手动切回你的输入法，或先打开一下本 App 让服务起来再试",
                AppControlToolText.imeServiceDown());
    }

    @Test
    public void statusKeysStayStable() {
        assertEquals("打字通道已启用", AppControlToolText.KEY_IME_ENABLED);
        assertEquals("现在是打字通道", AppControlToolText.KEY_IME_OURS);
        assertEquals("保持状态（打完不切回）", AppControlToolText.KEY_IME_HELD);
        assertEquals("可自动切换（有权限）", AppControlToolText.KEY_IME_CAN_SILENT);
        assertEquals("当前输入法", AppControlToolText.KEY_IME_CURRENT);
        assertEquals("你原来的输入法", AppControlToolText.KEY_IME_SAVED);
    }
}