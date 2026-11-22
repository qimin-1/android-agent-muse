package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

public class TaskScheduleTextTest {

    @Test
    public void frequencyNamesAndButtonClamp() {
        assertEquals(Arrays.asList("只执行一次", "每天", "每周"),
                Arrays.asList(TaskScheduleText.frequencyNames()));
        assertEquals("频率：只执行一次  ▾", TaskScheduleText.frequencyButton(-3));
        assertEquals("频率：每天  ▾", TaskScheduleText.frequencyButton(1));
        assertEquals("频率：每周  ▾", TaskScheduleText.frequencyButton(9));
        assertEquals("执行频率", TaskScheduleText.frequencyPickerTitle());
    }

    @Test
    public void weekdayNamesAndButtonClamp() {
        assertEquals(Arrays.asList("周一", "周二", "周三", "周四", "周五", "周六", "周日"),
                Arrays.asList(TaskScheduleText.weekdayNames()));
        assertEquals("星期：周一  ▾", TaskScheduleText.weekdayButton(0));
        assertEquals("星期：周三  ▾", TaskScheduleText.weekdayButton(3));
        assertEquals("星期：周日  ▾", TaskScheduleText.weekdayButton(8));
    }

    @Test
    public void onceScheduleKeepsPrefixAndDateFormat() {
        String text = TaskScheduleText.scheduleText(0, 1700000000000L, 1);
        assertTrue(text, text.matches("只执行一次：\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}"));
    }

    @Test
    public void dailyScheduleFormatsHourAndMinute() {
        assertEquals("每天 08:05", TaskScheduleText.scheduleText(1, 8 * 60 + 5, 1));
    }

    @Test
    public void weeklyScheduleUsesClampedWeekday() {
        assertEquals("每周三 21:30", TaskScheduleText.scheduleText(2, 21 * 60 + 30, 3));
        assertEquals("每周一 09:00", TaskScheduleText.scheduleText(2, 9 * 60, 0));
        assertEquals("每周日 09:00", TaskScheduleText.scheduleText(2, 9 * 60, 9));
    }

    @Test
    public void fieldLabelsAreExact() {
        assertEquals("小时（0-23）", TaskScheduleText.hourLabel());
        assertEquals("24 小时制，如 8", TaskScheduleText.hourExample());
        assertEquals("分钟（0-59）", TaskScheduleText.minuteLabel());
        assertEquals("如 0", TaskScheduleText.minuteExample());
        assertEquals("多少分钟后执行（仅「只执行一次」用）", TaskScheduleText.delayLabel());
        assertEquals("如 30 表示半小时后", TaskScheduleText.delayExample());
    }

    @Test
    public void hourItemsCoverWholeDay() {
        String[] items = TaskScheduleText.hourItems();
        assertEquals(24, items.length);
        assertEquals("00 点", items[0]);
        assertEquals("09 点", items[9]);
        assertEquals("23 点", items[23]);
    }

    @Test
    public void minuteItemsStepFiveMinutes() {
        String[] items = TaskScheduleText.minuteItems();
        assertEquals(12, items.length);
        assertEquals("00 分", items[0]);
        assertEquals("05 分", items[1]);
        assertEquals("55 分", items[11]);
    }

    @Test
    public void pickerTitlesKeepBaseAndUnit() {
        assertEquals("从几点开始（小时）", TaskScheduleText.hourPickerTitle("从几点开始"));
        assertEquals("从几点开始（分钟）", TaskScheduleText.minutePickerTitle("从几点开始"));
        assertEquals("（小时）", TaskScheduleText.hourPickerTitle(""));
    }

    @Test
    public void editorLabelsAreExact() {
        assertEquals("从几点开始", TaskScheduleText.startLabel());
        assertEquals("选择开始时间", TaskScheduleText.startHint());
        assertEquals("到几点结束", TaskScheduleText.endLabel());
        assertEquals("选择结束时间", TaskScheduleText.endHint());
        assertEquals("哪几天", TaskScheduleText.daysLabel());
    }
}