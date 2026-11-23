package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群聊壳层文案的行为测试。 */
public class GmShellTextTest {

    @Test
    public void adminBadgeWithoutUnreadHasNoNumber() {
        assertEquals("🧑‍✈️ 管理员", GmShellText.adminBadge(0));
        assertEquals("🧑‍✈️ 管理员", GmShellText.adminBadge(-1));
    }

    @Test
    public void adminBadgeAppendsUnreadCount() {
        assertEquals("🧑‍✈️ 管理员 1", GmShellText.adminBadge(1));
        assertEquals("🧑‍✈️ 管理员 12", GmShellText.adminBadge(12));
    }

    @Test
    public void expertAndPoolFallbacks() {
        assertEquals("某个专家", GmShellText.expertFallback());
        assertEquals("预算超限移出", GmShellText.poolBudgetReason());
    }

    @Test
    public void buttonLabelsAreExact() {
        assertEquals("取消", GmShellText.cancelLabel());
        assertEquals("删除", GmShellText.deleteLabel());
    }

    @Test
    public void closeAndDoneLabelsAreExact() {
        assertEquals("关闭", GmShellText.closeLabel());
        assertEquals("完成", GmShellText.doneLabel());
    }

    @Test
    public void saveAndEditLabelsAreExact() {
        assertEquals("保存", GmShellText.saveLabel());
        assertEquals("编辑", GmShellText.editLabel());
    }

    @Test
    public void roleProbeMarkerIsExact() {
        assertEquals("阈值", GmShellText.roleProbeMarker());
    }

    @Test
    public void selfRoleAndSettingsTitle() {
        assertEquals("我", GmShellText.selfRole());
        assertEquals("群聊设置", GmShellText.settingsTitle());
    }

    @Test
    public void hubTabsKeepFourEntries() {
        String[] tabs = GmShellText.hubTabs();
        assertEquals(4, tabs.length);
        assertEquals("\ud83d\udc65 成员", tabs[0]);
        assertEquals("\ud83d\udcc4 方案", tabs[1]);
        assertEquals("\ud83d\udcca 用量", tabs[2]);
        assertEquals("\u2699 参数", tabs[3]);
    }

    @Test
    public void systemRoleIsExact() {
        assertEquals("系统", GmShellText.systemRole());
    }

    @Test
    public void startStopFollowsRunningState() {
        assertEquals("\u23f9 停止", GmShellText.startStop(true));
        assertEquals("\u25b6 讨论", GmShellText.startStop(false));
    }

    @Test
    public void waitingTitleUsesWholeSeconds() {
        assertEquals("群聊（甲 2 秒后发言）", GmShellText.waitingTitle("甲", 2500L));
    }

    @Test
    public void waitingTitleTruncatesSubSecondWait() {
        assertEquals("群聊（甲 0 秒后发言）", GmShellText.waitingTitle("甲", 999L));
    }

    @Test
    public void speakingTitleSaysRetrying() {
        assertEquals("群聊（甲 重试中…", GmShellText.speakingTitle("甲", true));
    }

    @Test
    public void speakingTitleSaysThinking() {
        assertEquals("群聊（甲 思考中…", GmShellText.speakingTitle("甲", false));
    }

    @Test
    public void roomTitleFallsBackOnlyForNull() {
        assertEquals("群聊", GmShellText.roomTitle(null));
        assertEquals("产品评审", GmShellText.roomTitle("产品评审"));
        assertEquals("", GmShellText.roomTitle(""));
    }

    @Test
    public void memberNameFallsBackOnlyForNull() {
        assertEquals("成员", GmShellText.memberName(null));
        assertEquals("小明", GmShellText.memberName("小明"));
        assertEquals("", GmShellText.memberName(""));
    }

    @Test
    public void inquiryBodyIncludesTheCount() {
        assertEquals("有 1 个问题需要你确认，点开填写后继续讨论", GmShellText.inquiryBody(1));
        assertEquals("有 3 个问题需要你确认，点开填写后继续讨论", GmShellText.inquiryBody(3));
    }

    @Test
    public void inquiryBodyKeepsZeroVerbatim() {
        assertEquals("有 0 个问题需要你确认，点开填写后继续讨论", GmShellText.inquiryBody(0));
    }

    @Test
    public void editMessageTitleIsExact() {
        assertEquals("编辑消息", GmShellText.editMessageTitle());
    }
}