package com.linyuan.app.ai;

/**
 * 执行校验（ReplyNudge）的界面提示与日志文案（r599 收口）。
 *
 * <p>回填给模型的英文 corrective prompt 不在这里。
 */
public final class ReplyNudgeText {

    private ReplyNudgeText() {
    }

    public static String labelFallback() {
        return "（只写了结论，没调工具）";
    }

    public static String discardNote() {
        return "这条操作没有真的执行，正在重新执行…";
    }

    public static String fabricatedLog(int nudges, String label) {
        return "检测到谎报完成（第 " + nudges + " 次）: " + label + " → 要求真正调用工具";
    }

    public static String announcementLog(int nudges, String snippet) {
        return "检测到『只说不做』(第 " + nudges + " 次)，追加执行提醒: " + snippet;
    }

    public static String claimedSendLog(String snippet) {
        return "检测到『谎报已发送』（本回合没打过字却声称发出去了），追加执行提醒: " + snippet;
    }
}