package com.linyuan.app.core;

/**
 * User-visible copy for the typing-channel input method service.
 *
 * <p>Kept out of {@code LinYuanImeService} so broadcasts, send verdicts and
 * editor-action names can be asserted on the JVM, and so a wording change is a
 * one-file diff instead of a Service edit.
 */
public final class ImeServiceText {

    private ImeServiceText() { }

    public static String typingDone(int done) {
        return "已逐字打进去 " + done + " 个字";
    }

    public static String typingPartial(int done, int total, String reason) {
        return "只打进去前 " + done + "/" + total + " 个字就停了（" + reason + "）";
    }

    public static String typingNone(String reason) {
        return "一个字都没打进去（" + reason + "）";
    }

    public static String actionSend() {
        return "SEND(发送)";
    }

    public static String actionSearch() {
        return "SEARCH(搜索)";
    }

    public static String actionGo() {
        return "GO(前往)";
    }

    public static String actionDone() {
        return "DONE(完成)";
    }

    public static String actionNext() {
        return "NEXT(下一项)";
    }

    public static String actionPrevious() {
        return "PREVIOUS(上一项)";
    }

    public static String actionNone() {
        return "NONE(不动作，回车=换行)";
    }

    public static String actionUnspecified() {
        return "UNSPECIFIED(未声明)";
    }

    public static String actionUnknown(int actionId) {
        return "未知(" + actionId + ")";
    }

    public static String sendUnverified() {
        return "已投递发送动作，但这个输入框读不回内容，无法确认是否真的发出去了";
    }

    public static String sendVerified(String actionName) {
        return "已触发发送并核实成功（" + actionName + "）";
    }

    public static String sendRejected(String actionName) {
        return "没能发送：这个输入框不接受发送动作（它声明的是 " + actionName
                + "，发送按钮在应用自己手里，只能点击屏幕上的发送按钮）";
    }

    public static String noInputTarget() {
        return "当前没有正在等待输入的输入框（请先点一下要输入的框，让光标出现）";
    }

    public static String submitFailed(String reason) {
        return "提交失败：" + reason;
    }

    public static String commitRejected() {
        return "输入框拒绝了这次提交";
    }
}