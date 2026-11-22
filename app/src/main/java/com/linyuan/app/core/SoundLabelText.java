package com.linyuan.app.core;

/** 设置页提示音按钮与设置结果文案。 */
public final class SoundLabelText {

    private SoundLabelText() { }

    public static String group(String toneName) {
        return "群聊提示音：" + toneName + " ▶";
    }

    public static String chat(String toneName) {
        return "单聊提示音：" + toneName + " ▶";
    }

    public static String picked(boolean group, String name) {
        return "已设置" + (group ? "群聊" : "单聊") + "提示音：" + name;
    }

    public static String pickerTitle(boolean group) {
        return group ? "选择群聊结束提示音" : "选择单聊回复提示音";
    }

    public static String ringtoneSet(String name) {
        return "已设为「" + name + "」";
    }

    public static String workToneTitle(String eventName) {
        return "给「" + eventName + "」选音效（点一下试听）";
    }

    public static String workToneSet(String eventName, String toneLabel) {
        return "「" + eventName + "」音效已设为：" + toneLabel;
    }

    public static String preview(String toneName) {
        return "试听：" + toneName;
    }

    /** 系统把该通知通道关掉时，按钮文字后面追加的警告。 */
    public static String channelBlocked() {
        return "　⚠️ 系统已关闭该通知";
    }

    public static String blockedSuffix(boolean blocked) {
        return blocked ? channelBlocked() : "";
    }

    public static String silent() {
        return "静音";
    }

    public static String eventRowSkipped(int event, int rowCount) {
        return "音效事件 " + event + " 没有对应的界面行（rowIds 长度 " + rowCount + "），已跳过";
    }
}