package com.linyuan.app.ai;

/** VC_SDIAG 流式诊断日志文案：首增量、轮末汇总与两种「不是真流式」告警。 */
public final class StreamDiagText {

    private StreamDiagText() { }

    public static String firstContent(long offsetMs, int length, String snippet) {
        return "content 首增量 t+" + offsetMs + "ms 长度=" + length + " 内容=" + snippet;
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
}