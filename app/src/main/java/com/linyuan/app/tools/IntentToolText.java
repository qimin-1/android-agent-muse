package com.linyuan.app.tools;

/**
 * 地图与短信工具的回执（r590 收口）：两条参数错误、地图打开/无应用、
 * 短信直发/无权限/打开失败与联系人查不到。
 */
public final class IntentToolText {

    private IntentToolText() {
    }

    public static String targetRequired() {
        return "target 不能为空";
    }

    public static String mapOpened(String target) {
        return "已打开系统地图 App，目的地：" + target + "（路线和开始导航请在那边确认）";
    }

    public static String noMapApp(String message) {
        return "没有可用的地图应用：" + message;
    }

    public static String toAndTextRequired() {
        return "to 和 text 都要给";
    }

    public static String contactMissing(String to) {
        return "联系人里没找到「" + to + "」，请直接给号码";
    }

    public static String smsSent(String to, String text) {
        return "短信已发出：" + to + " ← " + text;
    }

    public static String sendFailed(String message) {
        return "发送失败：" + message;
    }

    public static String noSmsPermission() {
        return "没有直接发短信的权限，已打开短信界面并填好收件人和内容，请点发送。";
    }

    public static String smsOpenFailed(String message) {
        return "打不开短信界面：" + message;
    }
}