package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the group-chat entry toasts. */
public class GmUserNoticesTest {

    @Test
    public void roomBusySuggestsPausing() {
        assertEquals("这个群正在讨论中…可先暂停", GmUserNotices.roomBusy());
    }

    @Test
    public void noMembersPointsAtTheMemberButton() {
        assertEquals("先添加成员（点右上角「👥 成员」）", GmUserNotices.noMembers());
    }

    @Test
    public void visionWarningOnlyFiresForPositiveCounts() {
        assertFalse(GmUserNotices.shouldWarnVision(0));
        assertFalse(GmUserNotices.shouldWarnVision(-1));
        assertTrue(GmUserNotices.shouldWarnVision(1));
        assertTrue(GmUserNotices.shouldWarnVision(3));
    }

    @Test
    public void visionWarningIncludesTheCount() {
        assertEquals("有 1 张图片没识别成功，可以点聊天区的「重新识别」再试",
                GmUserNotices.visionFailed(1));
        assertEquals("有 3 张图片没识别成功，可以点聊天区的「重新识别」再试",
                GmUserNotices.visionFailed(3));
    }

    @Test
    public void recordedRequirementsPointsAtTheDiscussButton() {
        assertEquals("已记下你的需求。点下面「▶ 讨论」开启，他们就会开始讨论",
                GmUserNotices.requirementsRecorded());
    }
}