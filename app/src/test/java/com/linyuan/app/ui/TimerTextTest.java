package com.linyuan.app.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 「定时激活」面板固定文案的精确值（r506 收口）。 */
public class TimerTextTest {

    @Test
    public void headerAndMasterAreExact() {
        assertEquals("⏰ 定时激活", TimerText.title());
        assertTrue(TimerText.hint().startsWith("到点自动唤醒主助手"));
        assertEquals("定时激活", TimerText.masterLabel());
        assertEquals("触发时间", TimerText.sectionTriggerTimes());
    }

    @Test
    public void groupHeadsAndEmptyStatesAreExact() {
        assertEquals("我设的（每天 / 每星期，重复触发 · 它动不了）", TimerText.userHead());
        assertTrue(TimerText.userEmpty().startsWith("还没有。点下面「＋ 添加时间」"));
        assertEquals("＋ 添加时间", TimerText.addTime());
        assertEquals("用户", TimerText.ownerUser());
        assertEquals("它自己设的（只响一次 · 你可以撤，它自己也能撤）", TimerText.selfHead());
        assertEquals("暂时没有。它需要接着干活时会自己排。", TimerText.selfEmpty());
        assertEquals("助手", TimerText.ownerAssistant());
        assertEquals("撤掉", TimerText.remove());
        assertEquals("已撤掉", TimerText.removed());
        assertEquals("子智能体的活儿（到点自己开工 · 你可以撤）", TimerText.jobsHead());
        assertTrue(TimerText.jobsEmpty().startsWith("现在没有。派了活儿"));
        assertEquals("活儿", TimerText.ownerJob());
    }

    @Test
    public void jobRowsAndToastsAreExact() {
        assertEquals("等时间到（约 3 分钟后开工）", TimerText.jobDue(3));
        assertEquals("已跑 90 秒", TimerText.jobRunning(90));
        assertEquals("🧩 子智能体 · 已跑 90 秒", TimerText.jobLine("子智能体", "已跑 90 秒"));
        assertEquals("这个活儿已经不在了", TimerText.jobGone());
        assertEquals("已叫停：子智能体", TimerText.jobStopped("子智能体"));
    }

    @Test
    public void dayRepeatAndFailsAreExact() {
        assertEquals("重复", TimerText.sectionRepeat());
        assertEquals("每天", TimerText.everyDay());
        assertEquals("按星期选", TimerText.pickDays());
        assertEquals("选中的星期才会触发；一个都不选就等于每天。", TimerText.daysTip());
        assertEquals("失败记录", TimerText.sectionFails());
        assertEquals("没有失败过。", TimerText.failsEmpty());
        assertEquals("清空失败记录", TimerText.clearFails());
        assertEquals("定时激活已保存", TimerText.savedToast(true));
        assertEquals("定时激活已关闭", TimerText.savedToast(false));
    }

    @Test
    public void timeEntryAndPickerAreExact() {
        assertEquals("添加时间", TimerText.timeEntryAdd());
        assertEquals("编辑时间点", TimerText.timeEntryEdit());
        assertEquals("🕐 点这里选时间  ▾", TimerText.pickTimeButton(""));
        assertEquals("🕐 08:30  ▾", TimerText.pickTimeButton("08:30"));
        assertTrue(TimerText.contentLabel().startsWith("到点让助手干什么（可留空"));
        assertTrue(TimerText.contentHint().startsWith("如：搜一下 AI 短剧"));
        assertEquals("先选时间", TimerText.needTime());
        assertEquals("选择时间", TimerText.pickTimeTitle());
        assertEquals("07 时", TimerText.hourLabel(7));
        assertEquals("05 分", TimerText.minuteLabel(5));
        assertEquals("上下滑动选择", TimerText.wheelTip());
        assertArrayEquals(new String[]{"1", "周一"}, TimerText.weekdayLabels()[0]);
        assertEquals(7, TimerText.weekdayLabels().length);
        assertEquals("周日", TimerText.weekdayLabels()[6][1]);
    }
}