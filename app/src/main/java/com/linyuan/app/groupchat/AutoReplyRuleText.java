package com.linyuan.app.groupchat;

/**
 * 自动回复时段规则的描述文案（r580 收口）：星期名、三种整周说法、单日前缀、未选/次日后缀，
 * 以及读写规则的失败日志。
 *
 * <p>`DAY_NAMES` 仍由 AutoReplyRule 暴露给界面，但字面量只在本类维护。
 */
public final class AutoReplyRuleText {

    private AutoReplyRuleText() {
    }

    public static String[] dayNames() {
        return new String[]{"一", "二", "三", "四", "五", "六", "日"};
    }

    public static String daily() {
        return "每天";
    }

    public static String workdays() {
        return "工作日";
    }

    public static String weekend() {
        return "周末";
    }

    public static String dayPrefix() {
        return "周";
    }

    public static String noWeekday() {
        return "（未选星期）";
    }

    public static String nextDaySuffix() {
        return "（次日）";
    }

    public static String readFailedLog(String error) {
        return "读时段规则失败: " + error;
    }

    public static String writeFailedLog(String error) {
        return "写时段规则失败: " + error;
    }
}