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

    @Test
    public void managerEntriesAreExact() {
        assertEquals("新建 / 管理", AutoReplyText.newManageLabel());
        assertEquals("＋ 新建时段", AutoReplyText.newRuleButton());
    }

    @Test
    public void cardTitleCombinesPauseAndMasterSuffixes() {
        assertEquals("（已暂停）", AutoReplyText.pausedSuffix());
        assertEquals("📱 夜间回复", AutoReplyText.cardTitle("夜间回复", true, false));
        assertEquals("📱 夜间回复（已暂停）", AutoReplyText.cardTitle("夜间回复", false, false));
        assertEquals("📱 夜间回复（已暂停）（总开关关着）",
                AutoReplyText.cardTitle("夜间回复", false, true));
        assertEquals("📱 夜间回复（总开关关着）", AutoReplyText.cardTitle("夜间回复", true, true));
    }

    @Test
    public void whenLineOnlyShowsInWindowWhenEnabled() {
        assertEquals("时段：每天 08:00-18:00",
                AutoReplyText.whenLine("每天 08:00-18:00", false, true));
        assertEquals("时段：每天 08:00-18:00　·　✔ 当前在时段内",
                AutoReplyText.whenLine("每天 08:00-18:00", true, true));
        assertEquals("时段：每天 08:00-18:00",
                AutoReplyText.whenLine("每天 08:00-18:00", true, false));
    }

    @Test
    public void deleteCopyKeepsNameAndDescription() {
        assertEquals("删除这个回复时段？", AutoReplyText.deleteTitle());
        assertEquals("夜间回复\n每天 08:00-18:00\n\n删除后这个时段不再触发自动回复，无法恢复。",
                AutoReplyText.deleteBody("夜间回复", "每天 08:00-18:00"));
    }

    @Test
    public void toggleLabelAndToastFollowState() {
        assertEquals("暂停", AutoReplyText.toggleLabel(true));
        assertEquals("启用", AutoReplyText.toggleLabel(false));
        assertEquals("该时段已启用", AutoReplyText.toggleToast(true));
        assertEquals("该时段已暂停", AutoReplyText.toggleToast(false));
        assertEquals("已启用", AutoReplyText.taskToggleToast(true));
        assertEquals("已暂停", AutoReplyText.taskToggleToast(false));
    }

    @Test
    public void quickButtonsAreExact() {
        assertEquals("清空", AutoReplyText.quickClear());
        assertEquals("每天", AutoReplyText.quickEveryDay());
        assertEquals("工作日", AutoReplyText.quickWorkday());
    }

    @Test
    public void weekdayButtonAndPickerTitles() {
        assertEquals("周一", AutoReplyText.weekdayButton("一"));
        assertEquals("周日", AutoReplyText.weekdayButton("日"));
        assertEquals("星期几", AutoReplyText.weekdayPickerTitle());
        assertEquals("思考深度", AutoReplyText.thinkPickerTitle());
    }

    @Test
    public void startEndDisplayKeepFullWidthSpacing() {
        assertEquals("从　08:00　▾", AutoReplyText.startDisplay("08:00"));
        assertEquals("到　18:00　▾", AutoReplyText.endDisplay("18:00"));
    }

    @Test
    public void previewLineKeepsDescription() {
        assertEquals("这段期间收到微信消息会自动回复：\n每天 08:00-18:00",
                AutoReplyText.previewLine("每天 08:00-18:00"));
    }

    @Test
    public void blockedCopyHandlesMissingHint() {
        assertEquals("自动回复没能生效", AutoReplyText.blockedTitle());
        assertEquals("期间收到了微信消息，但因为「没动」，我没有动手。\n\n",
                AutoReplyText.blockedBody("没动", null));
        assertEquals("期间收到了微信消息，但因为「没动」，我没有动手。\n\n⚠️ 还缺：通知使用权（门铃）",
                AutoReplyText.blockedBody("没动", "⚠️ 还缺：通知使用权（门铃）"));
    }

    @Test
    public void permissionPromptAndReminderLog() {
        assertEquals("去打开", AutoReplyText.openSettings());
        assertEquals("提醒失败: boom", AutoReplyText.reminderFailed() + "boom");
    }
}