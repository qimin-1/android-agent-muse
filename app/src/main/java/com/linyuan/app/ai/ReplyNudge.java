package com.linyuan.app.ai;

/**
 * 主助手「只说不做」的三类纠正：谎报完成、只宣布不执行、谎报已发送。
 *
 * 三者的前置条件并不相同（历史行为，改动前先补测试）：
 * - 谎报完成要求本轮既没调工具、也没有任何工具日志；
 * - 只宣布不执行不要求工具日志为空；
 * - 谎报已发送不要求本轮没调工具（它自己会看日志里有没有打字工具）。
 */
public final class ReplyNudge {

    public enum Kind { NONE, FABRICATED, ANNOUNCEMENT, CLAIMED_SEND }

    public static final int MAX_NUDGES = 2;

    private ReplyNudge() { }

    public static Kind decide(String content, String toolLog, boolean sendTools,
            boolean hasHandler, boolean hasToolCalls, int nudgesUsed) {
        if (content == null || content.isEmpty()) return Kind.NONE;
        if (!sendTools || !hasHandler) return Kind.NONE;
        if (nudgesUsed >= MAX_NUDGES) return Kind.NONE;

        boolean logEmpty = toolLog == null || toolLog.trim().isEmpty();
        if (hasToolCalls) return Kind.NONE;

        String fab = ReplyGuard.findFabricatedToolLine(content);
        boolean claimOnly = fab == null && ReplyGuard.looksLikeActionClaim(content);
        if (logEmpty && (fab != null || claimOnly)) return Kind.FABRICATED;

        if (ReplyGuard.looksLikeAnnouncement(content)) return Kind.ANNOUNCEMENT;

        if (ReplyGuard.claimsSentButNeverTyped(content, toolLog)) return Kind.CLAIMED_SEND;
        return Kind.NONE;
    }

    /** 日志里的标签：具体工具名，或「只写了结论」。 */
    public static String label(Kind kind, String content) {
        if (kind != Kind.FABRICATED) return kind.name();
        String fab = ReplyGuard.findFabricatedToolLine(content);
        return fab != null ? fab : "（只写了结论，没调工具）";
    }

    /** 回填给模型的「你刚才那条」正文。 */
    public static String assistantContent(Kind kind, String content) {
        return kind == Kind.FABRICATED ? ReplyGuard.stripFabricatedToolLines(content) : content;
    }

    /** 只有「只宣布不执行」这条会把这条正文算进最终答复。 */
    public static boolean countsTowardAnswer(Kind kind) {
        return kind == Kind.ANNOUNCEMENT;
    }

    /** 界面上的「这条没执行」提示；其余两类返回 null。 */
    public static String discardNote(Kind kind) {
        return kind == Kind.FABRICATED ? "这条操作没有真的执行，正在重新执行…" : null;
    }

    public static String followUpPrompt(Kind kind, String content) {
        switch (kind) {
            case FABRICATED:
                return "You just said this was **already done, but it never actually happened** — there is no such tool call in the system, "
                        + "and nothing changed on the user's side (the screen and web pages are exactly as they were). "
                        + "**Issue the real tool call right now** to get it done, then report the actual result; "
                        + "if you cannot do it, tell the user plainly that it was not done and why.";
            case ANNOUNCEMENT:
                return "The action you just announced has not actually been performed. **Call the appropriate tool immediately** to complete it — no more describing it in words, "
                        + "and no more asking the user for permission. Once it is done, tell the user the concrete result in Chinese.";
            case CLAIMED_SEND:
                return "Your last message claimed the message was sent, but you **never called the typing tool at all** — it cannot possibly have gone out. "
                        + "Do not fake it. Actually do it now: first use take_screenshot to see the current screen, "
                        + "open the conversation, then **use type with send=true** to enter the content and send it. "
                        + "If you truly cannot, state honestly that it was not sent and which step you got stuck on.";
            default:
                return "";
        }
    }

    /** 日志前缀文案（不同类别的日志级别与截断长度历史上不一样）。 */
    public static String logMessage(Kind kind, String content, int nudgesUsed) {
        switch (kind) {
            case FABRICATED:
                return "检测到谎报完成（第 " + nudgesUsed + " 次）: " + label(kind, content)
                        + " → 要求真正调用工具";
            case ANNOUNCEMENT:
                return "检测到『只说不做』(第 " + nudgesUsed + " 次)，追加执行提醒: "
                        + content.substring(0, Math.min(40, content.length()));
            case CLAIMED_SEND:
                return "检测到『谎报已发送』（本回合没打过字却声称发出去了）"
                        + "，追加执行提醒: " + content.substring(0, Math.min(60, content.length()));
            default:
                return "";
        }
    }

    public static boolean logsAsWarning(Kind kind) {
        return kind != Kind.ANNOUNCEMENT;
    }
}
