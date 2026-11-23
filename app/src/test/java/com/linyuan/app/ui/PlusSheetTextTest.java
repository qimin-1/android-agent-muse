package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r583：锁定输入框两个面板的入口名与工具轮数提示。 */
public class PlusSheetTextTest {

    @Test
    public void gridLabels() {
        assertEquals("拍照", PlusSheetText.photo());
        assertEquals("相册", PlusSheetText.album());
        assertEquals("文件", PlusSheetText.file());
        assertEquals("新建对话", PlusSheetText.newConversation());
        assertEquals("历史对话", PlusSheetText.history());
        assertEquals("上下文用量", PlusSheetText.tokenUsage());
        assertEquals("感知树", PlusSheetText.perceptionTree());
        assertEquals("画廊", PlusSheetText.gallery());
        assertEquals("定时任务", PlusSheetText.scheduledTasks());
        assertEquals("服务商", PlusSheetText.provider());
        assertEquals("💻 连电脑", PlusSheetText.connectPc());
    }

    @Test
    public void iconVariants() {
        assertEquals("＋ 新建对话", PlusSheetText.newConversationIcon());
        assertEquals("🕘 历史对话", PlusSheetText.historyIcon());
        assertEquals("🕘 历史对话（3）", PlusSheetText.historyWithCount(3));
        assertEquals("📊 用量", PlusSheetText.usageIcon());
        assertEquals("主助手", PlusSheetText.asstHub());
    }

    @Test
    public void toolIterTexts() {
        assertEquals("工具轮数", PlusSheetText.toolIterLabel());
        assertEquals("填个数字", PlusSheetText.numberRequired());
        assertEquals("正在生成回复，稍后再开新对话", PlusSheetText.busyHint());
        assertEquals("工具轮数已设为 12（主对话、助手、定时激活、子智能体都按这个来）",
                PlusSheetText.toolIterSaved(12));
    }
}