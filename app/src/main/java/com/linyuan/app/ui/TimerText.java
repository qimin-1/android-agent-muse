package com.linyuan.app.ui;

import java.util.Locale;

/** 「定时激活」面板的固定文案：标题、三个分组、任务行、重复选择、失败记录与时间选择器。 */
public final class TimerText {

    private TimerText() { }

    public static String title() {
        return "⏰ 定时激活";
    }

    public static String hint() {
        return "到点自动唤醒主助手，让它接着干活（不用你开口）。默认关闭。";
    }

    public static String masterLabel() {
        return "定时激活";
    }

    public static String sectionTriggerTimes() {
        return "触发时间";
    }

    public static String userHead() {
        return "我设的（每天 / 每星期，重复触发 · 它动不了）";
    }

    public static String userEmpty() {
        return "还没有。点下面「＋ 添加时间」加一个，比如 00:00、03:00。";
    }

    public static String addTime() {
        return "＋ 添加时间";
    }

    public static String ownerUser() {
        return "用户";
    }

    public static String selfHead() {
        return "它自己设的（只响一次 · 你可以撤，它自己也能撤）";
    }

    public static String selfEmpty() {
        return "暂时没有。它需要接着干活时会自己排。";
    }

    public static String ownerAssistant() {
        return "助手";
    }

    public static String remove() {
        return "撤掉";
    }

    public static String removed() {
        return "已撤掉";
    }

    public static String jobsHead() {
        return "子智能体的活儿（到点自己开工 · 你可以撤）";
    }

    public static String jobsEmpty() {
        return "现在没有。派了活儿（含「过会儿再做」那种）会在这里显示。";
    }

    public static String ownerJob() {
        return "活儿";
    }

    public static String jobDue(long minutes) {
        return "等时间到（约 " + minutes + " 分钟后开工）";
    }

    public static String jobRunning(long seconds) {
        return "已跑 " + seconds + " 秒";
    }

    public static String jobLine(String who, String when) {
        return "🧩 " + who + " · " + when;
    }

    public static String jobGone() {
        return "这个活儿已经不在了";
    }

    public static String jobStopped(String who) {
        return "已叫停：" + who;
    }

    public static String sectionRepeat() {
        return "重复";
    }

    public static String everyDay() {
        return "每天";
    }

    public static String pickDays() {
        return "按星期选";
    }

    public static String daysTip() {
        return "选中的星期才会触发；一个都不选就等于每天。";
    }

    public static String sectionFails() {
        return "失败记录";
    }

    public static String failsEmpty() {
        return "没有失败过。";
    }

    public static String clearFails() {
        return "清空失败记录";
    }

    public static String savedToast(boolean on) {
        return on ? "定时激活已保存" : "定时激活已关闭";
    }

    public static String timeEntryAdd() {
        return "添加时间";
    }

    public static String timeEntryEdit() {
        return "编辑时间点";
    }

    public static String pickTimeButton(String current) {
        return "🕐 " + (current.isEmpty() ? "点这里选时间" : current) + "  ▾";
    }

    public static String contentLabel() {
        return "到点让助手干什么（可留空 = 走通用自我激活）";
    }

    public static String contentHint() {
        return "如：搜一下 AI 短剧最新消息，给我 3 条";
    }

    public static String needTime() {
        return "先选时间";
    }

    public static String pickTimeTitle() {
        return "选择时间";
    }

    public static String hourLabel(int hour) {
        return String.format(Locale.ROOT, "%02d 时", hour);
    }

    public static String minuteLabel(int minute) {
        return String.format(Locale.ROOT, "%02d 分", minute);
    }

    public static String wheelTip() {
        return "上下滑动选择";
    }

    public static String[][] weekdayLabels() {
        return new String[][]{{"1", "周一"}, {"2", "周二"}, {"3", "周三"}, {"4", "周四"},
                {"5", "周五"}, {"6", "周六"}, {"7", "周日"}};
    }
}