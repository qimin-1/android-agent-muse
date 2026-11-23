package com.linyuan.app.voice;

/**
 * 实时通话的界面状态与错误文案（r539 收口）。
 *
 * <p>通话胶囊、状态行、实时转写行与权限/转写失败提示都从这里取；
 * 「正在听…」等状态行是通话体验的一部分，改字必须同步改测试。
 */
public final class CallSessionText {

    private CallSessionText() {
    }

    public static String micPermissionNeeded() {
        return "需要麦克风权限才能通话，授权后再点一次通话";
    }

    // ==== 顶部通话胶囊 ====

    public static String callModeActive() {
        return "📞通话中";
    }

    public static String callModeIdle() {
        return "📞通话";
    }

    public static String callEnded() {
        return "通话已结束";
    }

    // ==== 状态行 / 实时转写 ====

    public static String statusLive() {
        return "实时通话中：直接说话，不用按任何键";
    }

    public static String listening() {
        return "正在听…";
    }

    public static String interrupted() {
        return "已打断，请继续说…";
    }

    public static String waitReply() {
        return "我正在回复，请等我说完再讲";
    }

    public static String recognizing() {
        return "识别中…";
    }

    public static String notHeard() {
        return "没听清，请再说一次";
    }

    public static String transcriptKept() {
        return "文字已保留，可随时重播";
    }

    public static String pausedHint() {
        return "已暂停，想好了点 ▶ 继续";
    }

    public static String pausedTranscript() {
        return "已暂停录音";
    }

    public static String resumeHint() {
        return "继续录音中…";
    }

    // ==== 转写失败 ====

    public static String unknownError() {
        return "未知错误";
    }

    public static String transcribeFailedLog(String reason) {
        return "通话转写失败: " + reason;
    }

    public static String transcribeFailed(String reason) {
        return "语音转文字失败：" + reason;
    }

    // ==== 通话摘要 ====

    public static String callSummary(String duration) {
        return "📞 本次通话 " + duration;
    }
}