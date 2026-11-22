package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 定时任务卡片文案的行为测试。 */
public class TaskCardTextTest {

    @Test
    public void titleFallsBackForNullOrEmptyAndAddsPauseSuffix() {
        assertEquals("⏰ 定时任务", TaskCardText.title(null, true));
        assertEquals("⏰ 定时任务（已暂停）", TaskCardText.title("", false));
        assertEquals("⏰ AI新闻早报", TaskCardText.title("AI新闻早报", true));
        assertEquals("⏰ AI新闻早报（已暂停）", TaskCardText.title("AI新闻早报", false));
    }

    @Test
    public void promptLineKeepsRawText() {
        assertEquals("要做的事：搜一下新闻", TaskCardText.promptLine("搜一下新闻"));
        assertEquals("要做的事：", TaskCardText.promptLine(null));
        assertEquals("要做的事：", TaskCardText.promptLine(""));
    }

    @Test
    public void statusLineOmitsZeroFailuresAndOptionalFlag() {
        assertEquals("已执行 3 次", TaskCardText.statusLine(3, 0, false));
        assertEquals("已执行 3 次　·　连续失败 2 次", TaskCardText.statusLine(3, 2, false));
        assertEquals("已执行 3 次　·　仅在有内容时提醒", TaskCardText.statusLine(3, 0, true));
        assertEquals("已执行 0 次　·　连续失败 1 次　·　仅在有内容时提醒",
                TaskCardText.statusLine(0, 1, true));
    }

    @Test
    public void modelLineShowsGlobalFallbackAndThinkLevel() {
        assertEquals("🤖 全局模型", TaskCardText.modelLine(null, -1));
        assertEquals("🤖 全局模型", TaskCardText.modelLine("", -1));
        assertEquals("🤖 gpt-4o", TaskCardText.modelLine("gpt-4o", -1));
        assertEquals("🤖 gpt-4o　·　思考：高", TaskCardText.modelLine("gpt-4o", 3));
    }

    @Test
    public void thinkLevelNameClamps() {
        assertEquals("关", TaskCardText.thinkLevelName(-2));
        assertEquals("关", TaskCardText.thinkLevelName(0));
        assertEquals("最高", TaskCardText.thinkLevelName(4));
        assertEquals("最高", TaskCardText.thinkLevelName(9));
    }

    @Test
    public void deleteCopyKeepsTitleAndSchedule() {
        assertEquals("删除这个定时任务？", TaskCardText.deleteTitle());
        assertEquals("AI新闻早报\n每天 09:00\n\n删除后不会再执行，无法恢复。",
                TaskCardText.deleteBody("AI新闻早报", "每天 09:00"));
        assertEquals("定时任务\n每天 09:00\n\n删除后不会再执行，无法恢复。",
                TaskCardText.deleteBody(null, "每天 09:00"));
        assertEquals("\n每天 09:00\n\n删除后不会再执行，无法恢复。",
                TaskCardText.deleteBody("", "每天 09:00"));
    }

    @Test
    public void nextSuffixKeepsFullWidthSpacing() {
        assertEquals("　·　下次：2026-11-24 09:00", TaskCardText.nextSuffix("2026-11-24 09:00"));
    }
}