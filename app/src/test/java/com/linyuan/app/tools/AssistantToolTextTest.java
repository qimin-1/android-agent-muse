package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AssistantToolTextTest {

    @Test
    public void subAgentActions() {
        assertEquals("新建子智能体 设计师", AssistantToolText.subCreated("设计师"));
        assertEquals("建子智能体失败：设计师", AssistantToolText.subCreateFailed("设计师"));
        assertEquals("删掉子智能体 设计师", AssistantToolText.subDeleted("设计师"));
        assertEquals("删子智能体失败：设计师", AssistantToolText.subDeleteFailed("设计师"));
        assertEquals("改了子智能体 设计师", AssistantToolText.subUpdated("设计师"));
        assertEquals("改子智能体失败：设计师", AssistantToolText.subUpdateFailed("设计师"));
        assertEquals("派给子智能体 设计师", AssistantToolText.subDispatched("设计师"));
        assertEquals("子智能体 设计师 没做成", AssistantToolText.subDispatchFailed("设计师"));
    }

    @Test
    public void archiveActions() {
        assertEquals("档案 +周会纪要", AssistantToolText.archiveAdded("周会纪要"));
        assertEquals("改档案：周会纪要", AssistantToolText.archiveUpdated("周会纪要"));
        assertEquals("档案移入归档（id 7）", AssistantToolText.archiveArchived(7L));
        assertEquals("从归档恢复（12）", AssistantToolText.archiveRestored(12L));
        assertEquals("查了档案 id 9", AssistantToolText.archiveRead(9L));
        assertEquals("翻了档案地图", AssistantToolText.archiveTree());
        assertEquals("看了归档", AssistantToolText.archiveList());
    }

    @Test
    public void noteActions() {
        assertEquals("记下：喜欢喝美式", AssistantToolText.noteAdded(false, "喜欢喝美式"));
        assertEquals("写给自己：别急", AssistantToolText.noteAdded(true, "别急"));
        assertEquals("改写：喝美式 → 喝拿铁",
                AssistantToolText.noteReplaced(false, "喝美式", "喝拿铁"));
        assertEquals("改写自述：急性子 → 慢一点",
                AssistantToolText.noteReplaced(true, "急性子", "慢一点"));
        assertEquals("删除：喝美式", AssistantToolText.noteRemoved(false, "喝美式"));
        assertEquals("删除自述：急性子", AssistantToolText.noteRemoved(true, "急性子"));
        assertEquals("翻看了自己的记忆", AssistantToolText.memoryListed());
    }
}