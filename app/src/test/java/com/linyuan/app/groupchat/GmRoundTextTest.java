package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 轮末与拉回席系统消息的行为测试。 */
public class GmRoundTextTest {

    @Test
    public void resumeSkippedKeepsBothNumbers() {
        assertEquals("本轮的 3 位角色上次已发言，直接进入第 5 轮。",
                GmRoundText.resumeSkipped(3, 5));
    }

    @Test
    public void roundSummaryKeepsProgress() {
        assertEquals("第 2 轮结束 · 已确认 1/3。",
                GmRoundText.roundSummary(2, 1, 3));
    }

    @Test
    public void inquirySummaryWithoutUrgent() {
        assertEquals("有 2 个问题需要向你确认，已汇总成询问稿。"
                        + "（你方便时回答即可；他们不会因为你还没答就停下讨论。）",
                GmRoundText.inquirySummary(2, false));
    }

    @Test
    public void inquirySummaryWithUrgent() {
        assertEquals("有 1 个问题需要向你确认，已汇总成询问稿。"
                        + "（你方便时回答即可；他们不会因为你还没答就停下讨论。）（含紧急提问）",
                GmRoundText.inquirySummary(1, true));
    }

    @Test
    public void doneKeepsActiveCount() {
        assertEquals("全员（4 位）都确认了最终方案，讨论完成。"
                        + "需要文档就在底部「\ud83d\udcc4 导出」里选一种。",
                GmRoundText.done(4));
    }

    @Test
    public void doneByDefaultKeepsCountsAndNames() {
        assertEquals("3/4 位已确认，其余 1 位（甲）连续两轮无新意见，视为默认同意，讨论完成。",
                GmRoundText.doneByDefault(3, 4, 1, "甲"));
    }

    @Test
    public void allSilentWithoutRemainingNames() {
        assertEquals("连续两轮所有角色都选择了不发言，讨论结束。",
                GmRoundText.allSilent(null));
    }

    @Test
    public void allSilentWithRemainingNames() {
        assertEquals("连续两轮所有角色都选择了不发言，讨论结束。 未确认：甲、乙。",
                GmRoundText.allSilent("甲、乙"));
    }

    @Test
    public void pulledBackWithoutReason() {
        assertEquals("甲 把「乙」拉回了讨论。",
                GmRoundText.pulledBack("甲", "乙", null));
    }

    @Test
    public void pulledBackWithBlankReason() {
        assertEquals("甲 把「乙」拉回了讨论。",
                GmRoundText.pulledBack("甲", "乙", "   "));
    }

    @Test
    public void pulledBackTrimsReason() {
        assertEquals("甲 把「乙」拉回了讨论：有补充",
                GmRoundText.pulledBack("甲", "乙", "  有补充  "));
    }
}