package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 自动回复开关、触发记录与权限提示文案的行为测试。 */
public class AutoReplyTextTest {

    @Test
    public void switchToastsAreExact() {
        assertEquals("已开启：在时段内收到微信消息会自动回复", AutoReplyText.enabledToast());
        assertEquals("已关闭自动回复", AutoReplyText.disabledToast());
    }

    @Test
    public void triggerRecordKeepsRawEvent() {
        assertEquals("还没有触发过。", AutoReplyText.neverTriggered());
        assertEquals("最近一次：10:30 已回复", AutoReplyText.lastTriggered("10:30 已回复"));
        assertEquals("最近一次：", AutoReplyText.lastTriggered(""));
    }

    @Test
    public void permissionsReadyTextIsExact() {
        assertEquals("✔ 通知使用权、无障碍服务都已开启，可以正常工作。",
                AutoReplyText.permissionsReady());
    }

    @Test
    public void missingBothUsesCommaSeparator() {
        assertEquals("⚠️ 还缺：通知使用权（门铃）、无障碍服务（我的手和眼睛）"
                        + "\n缺一个都不会生效。点这里去打开。",
                AutoReplyText.missingPermissions(false, false));
    }

    @Test
    public void missingNotificationOnly() {
        assertEquals("⚠️ 还缺：通知使用权（门铃）"
                        + "\n缺一个都不会生效。点这里去打开。",
                AutoReplyText.missingPermissions(false, true));
    }

    @Test
    public void missingAccessibilityOnly() {
        assertEquals("⚠️ 还缺：无障碍服务（我的手和眼睛）"
                        + "\n缺一个都不会生效。点这里去打开。",
                AutoReplyText.missingPermissions(true, false));
    }

    @Test
    public void promptAndToastTextsAreExact() {
        assertEquals("权限都齐了", AutoReplyText.permissionsAllGood());
        assertEquals("还不能开启自动回复", AutoReplyText.cannotEnableTitle());
    }

    @Test
    public void accessibilityHintsAreExact() {
        assertEquals("请在列表里找到「lin渊无障碍控制」并打开",
                AutoReplyText.accessibilityListHint());
        assertEquals("请手动到 设置→无障碍 里打开「lin渊无障碍控制」",
                AutoReplyText.accessibilitySettingsHint());
    }
}