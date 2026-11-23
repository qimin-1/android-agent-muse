package com.linyuan.app.data;

/**
 * 记忆整理器的运行日志、失败提示与两个协议标记（r565 收口）。
 *
 * <p>活动入队、重试扫描、单对话完成/失败的三种日志、执行 op/写实体失败、
 * 「重要」分类判定与「📞 本次通话」过滤前缀都在这里；改字只改一处。
 */
public final class MemoryConsolidatorText {

    private MemoryConsolidatorText() {
    }

    public static String activityLogged(int idleSec, long conversationId) {
        return "记一次活动，将在 " + idleSec + " 秒空闲后整理对话 " + conversationId;
    }

    public static String retryQueued(int count) {
        return "自动重试扫描：入队 " + count + " 个未整理对话";
    }

    public static String consolidateFailed(long conversationId, Object error) {
        return "整理对话 " + conversationId + " 失败：" + error;
    }

    public static String consolidateException(long conversationId, Object error) {
        return "对话 " + conversationId + " 整理异常：" + error;
    }

    public static String consolidateDone(long conversationId, int messages, int added,
                                         int updated, int entities) {
        return "对话 " + conversationId + " 整理完成：" + messages + " 条消息 → 新增 " + added
                + "、更新 " + updated + "、实体 " + entities;
    }

    public static String failureKept(long conversationId, String error) {
        return "对话 " + conversationId + " 整理失败（保持未处理，下次重扫）：" + error;
    }

    public static String failureRemembered(long conversationId, String error) {
        return "对话 " + conversationId + " 整理失败：" + error;
    }

    /** 模型给出的分类名，等于它时重要度按 0.8 记。 */
    public static String importantCategory() {
        return "重要";
    }

    public static String opFailed(String op, Object error) {
        return "执行 " + op + " 失败：" + error;
    }

    public static String entityWriteFailed(Object error) {
        return "写实体失败：" + error;
    }

    /** 通话时长记录行的前缀，整理记忆时整行丢弃。 */
    public static String callSummaryPrefix() {
        return "📞 本次通话";
    }
}