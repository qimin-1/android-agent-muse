package com.linyuan.app.groupchat;

/**
 * 「需要你确认的问题」草稿窗与反问区的全部文案（r551 收口）。
 *
 * <p>题号、选项 chip、输入框提示、反问面板、提交回执与归档日志都在这里；
 * 逐题问答与跳题说明按行拼装，改字只改一处。
 */
public final class GmInquiryText {

    private GmInquiryText() {
    }

    public static String draftHint() {
        return "请在每条问题下方填写你的回答，填完点右下角「✓ 保存并继续」。";
    }

    public static String questionTag(int index) {
        return "Q" + (index + 1);
    }

    public static String questionTagWithAsker(int index, String asker) {
        return questionTag(index) + " · " + askerLabel(asker);
    }

    public static String askerLabel(String asker) {
        return asker == null ? "成员" : asker;
    }

    public static String optionHint(boolean multi) {
        return multi ? "可多选" : "单选";
    }

    public static String optionChip(int index, String text) {
        return (char) ('A' + index) + "、" + text;
    }

    public static String answerSplitRegex() {
        return "；|;";
    }

    public static String joinDelimiter() {
        return "；";
    }

    public static String answerHint(boolean hasOptions, int index) {
        return hasOptions
                ? "不选上面的也行，直接在这里写你的答案…"
                : "在这里回答 " + questionTag(index) + " 的问题…";
    }

    public static String clarifyButton() {
        return "❓ 看不懂 / 反问";
    }

    public static String clarifyHint() {
        return "写下你看不懂的地方 / 你的反问…";
    }

    public static String clarifySend() {
        return "➤ 发送反问";
    }

    public static String emptyAskToast() {
        return "先写点什么再发";
    }

    public static String clarifyPending(String asker) {
        return "⏳ 正在请 " + askerLabel(asker) + " 解释…";
    }

    public static String clarifyFailed(String err) {
        return "❌ 反问失败：" + err;
    }

    public static String appendClarifyExchange(String existing, String ask, String reply) {
        return (existing == null ? "" : existing)
                + "[反问]" + ask + "\n[回应]" + reply + "\n\n";
    }

    public static String formatClarifyLog(String log, String asker) {
        if (log == null || log.trim().isEmpty()) {
            return "";
        }
        String t = log.trim();
        t = t.replace("[反问]", "🙋 你的反问：");
        t = t.replace("[回应]", "\n💬 " + askerLabel(asker) + " 的回应：");
        return t;
    }

    public static String laterButton() {
        return "稍后再说";
    }

    public static String saveButton() {
        return "✓ 保存并继续";
    }

    public static String noAnswerToast() {
        return "还没有填写任何回答";
    }

    public static String selfLabel() {
        return "我";
    }

    public static String selfAvatar() {
        return "🙋";
    }

    public static String submitToast(int answered, int skipped) {
        return skipped > 0
                ? "已提交 " + answered + " 条回答，" + skipped + " 条跳过，讨论继续"
                : "已提交 " + answered + " 条回答，讨论继续";
    }

    public static String archiveFailed(String message) {
        return "归档用户信息库失败: " + message;
    }

    public static String replyTitle() {
        return "【我对提问的回复】";
    }

    public static String skippedReply(int index, String asker, String question) {
        return "\n\n" + questionTag(index) + "（" + asker + "提问：" + question + "）\n"
                + "（这题我暂时跳过，没有回答。如果它很关键，可以在后面的讨论里再提一次。）";
    }

    public static String answeredReply(int index, String asker, String question, String answer) {
        return "\n\n" + questionTag(index) + "（" + asker + "提问：" + question + "）\n"
                + "我的回答：" + answer;
    }
}