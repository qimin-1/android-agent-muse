package com.linyuan.app.core;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 定时任务与微信自动回复里的频率、星期、时间摘要和字段标签文案。 */
public final class TaskScheduleText {

    private static final String[] FREQUENCIES = {"只执行一次", "每天", "每周"};

    private static final String[] WEEKDAYS = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private TaskScheduleText() { }

    public static String[] frequencyNames() {
        return FREQUENCIES.clone();
    }

    public static String frequencyButton(int type) {
        return "频率：" + FREQUENCIES[clamp(type, 0, 2)] + "  ▾";
    }

    public static String frequencyPickerTitle() {
        return "执行频率";
    }

    public static String[] weekdayNames() {
        return WEEKDAYS.clone();
    }

    public static String weekdayButton(int dayOfWeek) {
        return "星期：" + WEEKDAYS[clamp(dayOfWeek - 1, 0, 6)] + "  ▾";
    }

    /** scheduleType 0=只执行一次（绝对时间）、1=每天、2=每周；timeMillis 为当天分钟或绝对毫秒。 */
    public static String scheduleText(int scheduleType, long timeMillis, int dayOfWeek) {
        if (scheduleType == 0) {
            return "只执行一次：" + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                    .format(new Date(timeMillis));
        }
        int hour = (int) (timeMillis / 60);
        int minute = (int) (timeMillis % 60);
        String hm = String.format(Locale.CHINA, "%02d:%02d", hour, minute);
        if (scheduleType == 1) {
            return "每天 " + hm;
        }
        return "每" + WEEKDAYS[clamp(dayOfWeek - 1, 0, 6)] + " " + hm;
    }

    public static String[] hourItems() {
        String[] out = new String[24];
        for (int i = 0; i < 24; i++) {
            out[i] = String.format(Locale.CHINA, "%02d 点", i);
        }
        return out;
    }

    public static String[] minuteItems() {
        String[] out = new String[12];
        for (int i = 0; i < 12; i++) {
            out[i] = String.format(Locale.CHINA, "%02d 分", i * 5);
        }
        return out;
    }

    public static String hourPickerTitle(String base) {
        return base + "（小时）";
    }

    public static String minutePickerTitle(String base) {
        return base + "（分钟）";
    }

    public static String startLabel() {
        return "从几点开始";
    }

    public static String startHint() {
        return "选择开始时间";
    }

    public static String endLabel() {
        return "到几点结束";
    }

    public static String endHint() {
        return "选择结束时间";
    }

    public static String daysLabel() {
        return "哪几天";
    }

    public static String hourLabel() {
        return "小时（0-23）";
    }

    public static String hourExample() {
        return "24 小时制，如 8";
    }

    public static String minuteLabel() {
        return "分钟（0-59）";
    }

    public static String minuteExample() {
        return "如 0";
    }

    public static String delayLabel() {
        return "多少分钟后执行（仅「只执行一次」用）";
    }

    public static String delayExample() {
        return "如 30 表示半小时后";
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}