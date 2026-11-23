package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r571：锁定历史对话弹窗的空态、条目头、徽章、备注与删除文案。 */
public class HistoryPanelTextTest {

    @Test
    public void emptyAndHead() {
        assertEquals("暂无历史对话", HistoryPanelText.empty());
        assertEquals("对话3  ·  12 条", HistoryPanelText.head(3, false, 12));
        assertEquals("对话1（当前）  ·  7 条", HistoryPanelText.head(1, true, 7));
    }

    @Test
    public void badges() {
        assertEquals("失败 2", HistoryPanelText.failBadge(2));
        assertEquals("记忆", HistoryPanelText.memoryBadge());
        assertEquals("备注", HistoryPanelText.noteButton());
        assertEquals("（图片/文档消息）", HistoryPanelText.previewFallback());
    }

    @Test
    public void deleteFlow() {
        assertEquals("删除对话4", HistoryPanelText.deleteTitle(4));
        assertEquals("将永久删除这段对话的所有消息和语音，无法恢复。",
                HistoryPanelText.deleteBody());
        assertEquals("已删除对话4", HistoryPanelText.deletedToast(4));
    }

    @Test
    public void noteFlow() {
        assertEquals("已清除备注", HistoryPanelText.noteClearedToast());
        assertEquals("备注已保存", HistoryPanelText.noteSavedToast());
        assertEquals("✏️ 编辑备注", HistoryPanelText.noteTitle());
        assertEquals("给「对话2」打个标签", HistoryPanelText.noteSubtitle(2));
        assertEquals("如：周末计划 / 软考复习安排", HistoryPanelText.noteHint());
    }
}