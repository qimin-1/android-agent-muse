package com.linyuan.app.core;

/** 流式请求失败、暂停与限流降级时的诊断文案。 */
public final class StreamRunText {

    private StreamRunText() { }

    public static String requestFailed(String error) {
        return "对话请求失败: " + error;
    }

    public static String pausedDiscard() {
        return "用户暂停 → 丢弃这次请求，按暂停处理";
    }

    public static String rateLimitedRetry(String message) {
        return "流式被限流，3 秒后重试一次: " + message;
    }

    public static String pausedDuringRateLimit() {
        return "限流等待期间用户已暂停，不再重试";
    }

    public static String retryDowngraded(String message) {
        return "重试仍失败，降级非流式: " + message;
    }

    public static String continueNotice(int round) {
        return "上一段被上游掐断了，正在接着写…（第 " + round + " 次）";
    }
}