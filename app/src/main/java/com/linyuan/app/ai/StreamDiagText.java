package com.linyuan.app.ai;

/** VC_SDIAG 流式诊断日志文案：首增量、轮末汇总与两种「不是真流式」告警。 */
public final class StreamDiagText {

    private StreamDiagText() { }

    public static String firstContent(long offsetMs, int length, String snippet) {
        return "content 首增量 t+" + offsetMs + "ms 长度=" + length + " 内容=" + snippet;
    }

    public static String iterationStart(int iter, String model, Object maxTokens, Object tools) {
        return "===== iter " + iter + " 请求开始 model=" + model
                + " max_tokens=" + maxTokens + " tools=" + tools + " =====";
    }

    public static String summary(int iter, long durMs, int reasoningCount, int contentCount,
                                 long firstOffsetMs, long lastOffsetMs, long spanMs,
                                 int maxLen, int totalLen) {
        return "iter " + iter + " 流结束 用时=" + durMs + "ms"
                + " | 思考增量=" + reasoningCount + " 条"
                + " | 正文增量=" + contentCount + " 条"
                + " 首条t+" + (firstOffsetMs < 0 ? "-" : firstOffsetMs + "ms")
                + " 末条t+" + (lastOffsetMs < 0 ? "-" : lastOffsetMs + "ms")
                + " 跨度=" + spanMs + "ms"
                + " 单条最大=" + maxLen + "字符"
                + " 正文总长=" + totalLen;
    }

    public static String fewDeltas(int count) {
        return "⚠️ 正文只收到 " + count + " 个增量 → "
                + "上游没有分片下发（攒成一整块才发），这种情况客户端无法做流式";
    }

    public static String burstDeltas(int count, long spanMs) {
        return "⚠️ 正文 " + count + " 个增量全挤在 " + spanMs
                + "ms 内到达 → 上游是「批量推」，不是真流式";
    }

    public static String pausedKept(int chars) {
        return "用户暂停 → 主动断开连接，保留已生成的 " + chars + " 字";
    }

    public static String maxTokensCut() {
        return "本轮输出被 max_tokens 截断 (finish_reason=length)";
    }

    public static String truncated(String finishReason, boolean sawDone, int chars, int round) {
        return "回复被截断（finish_reason=" + (finishReason.isEmpty() ? "无" : finishReason)
                + " 收到DONE=" + sawDone + " 已有 " + chars
                + " 字）→ 第 " + round + " 次续写";
    }

    public static String streamBroke(String simpleName, String snippet, int chars) {
        return "流在中途断了（" + simpleName + ": " + snippet + "），已收到 "
                + chars + " 字 → 不当成失败，改判为截断";
    }

    public static String reasoningRetry(String styleId, int attempt) {
        return "思考为空且无正文 → 换参数风格重试: " + styleId + "（第 " + attempt + " 种）";
    }

    public static String reasoningProbe() {
        return "本轮有正文但无思考 → 不动界面内容，改为后台探测正确参数";
    }

    public static String groupReasoningRetry(String styleId, int attempt) {
        return "群聊思考为空且无正文 → 换参数风格重试: " + styleId + "（第 " + attempt + " 种）";
    }

    public static String groupReasoningProbe() {
        return "群聊本轮有正文但无思考 → 不动界面内容，改为后台探测正确参数";
    }
}