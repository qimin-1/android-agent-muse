package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StreamDiagTextTest {

    @Test
    public void firstContentKeepsOffsetLengthAndSnippet() {
        assertEquals("content 首增量 t+123ms 长度=5 内容=abc",
                StreamDiagText.firstContent(123, 5, "abc"));
    }

    @Test
    public void summaryKeepsAllSegments() {
        assertEquals("iter 2 流结束 用时=5000ms"
                        + " | 思考增量=3 条"
                        + " | 正文增量=12 条"
                        + " 首条t+100ms"
                        + " 末条t+4000ms"
                        + " 跨度=3900ms"
                        + " 单条最大=26字符"
                        + " 正文总长=9000",
                StreamDiagText.summary(2, 5000, 3, 12, 100, 4000, 3900, 26, 9000));
    }

    @Test
    public void summaryKeepsDashPlaceholderWhenNoDelta() {
        assertEquals("iter 1 流结束 用时=50ms"
                        + " | 思考增量=0 条"
                        + " | 正文增量=0 条"
                        + " 首条t+-"
                        + " 末条t+-"
                        + " 跨度=0ms"
                        + " 单条最大=0字符"
                        + " 正文总长=0",
                StreamDiagText.summary(1, 50, 0, 0, -1, -1, 0, 0, 0));
    }

    @Test
    public void fewDeltasExplainsBundledUpload() {
        assertEquals("⚠️ 正文只收到 2 个增量 → "
                        + "上游没有分片下发（攒成一整块才发），这种情况客户端无法做流式",
                StreamDiagText.fewDeltas(2));
    }

    @Test
    public void pausedAndCutLines() {
        assertEquals("用户暂停 → 主动断开连接，保留已生成的 42 字",
                StreamDiagText.pausedKept(42));
        assertEquals("本轮输出被 max_tokens 截断 (finish_reason=length)",
                StreamDiagText.maxTokensCut());
    }

    @Test
    public void truncatedFallsBackToNoReason() {
        assertEquals("回复被截断（finish_reason=length 收到DONE=false 已有 42 字）→ 第 2 次续写",
                StreamDiagText.truncated("length", false, 42, 2));
        assertEquals("回复被截断（finish_reason=无 收到DONE=true 已有 7 字）→ 第 1 次续写",
                StreamDiagText.truncated("", true, 7, 1));
    }

    @Test
    public void streamBrokeKeepsExceptionAndCount() {
        assertEquals("流在中途断了（IOException: boom），已收到 42 字 → 不当成失败，改判为截断",
                StreamDiagText.streamBroke("IOException", "boom", 42));
    }

    @Test
    public void iterationStartCarriesModelAndBudget() {
        assertEquals("===== iter 2 请求开始 model=m1 max_tokens=4096 tools=true =====",
                StreamDiagText.iterationStart(2, "m1", 4096, true));
        assertEquals("===== iter 0 请求开始 model=x max_tokens=null tools=false =====",
                StreamDiagText.iterationStart(0, "x", null, false));
    }

    @Test
    public void reasoningRetryAndProbe() {
        assertEquals("思考为空且无正文 → 换参数风格重试: low（第 2 种）",
                StreamDiagText.reasoningRetry("low", 2));
        assertEquals("本轮有正文但无思考 → 不动界面内容，改为后台探测正确参数",
                StreamDiagText.reasoningProbe());
        assertEquals("群聊思考为空且无正文 → 换参数风格重试: low（第 3 种）",
                StreamDiagText.groupReasoningRetry("low", 3));
        assertEquals("群聊本轮有正文但无思考 → 不动界面内容，改为后台探测正确参数",
                StreamDiagText.groupReasoningProbe());
    }

    @Test
    public void burstDeltasExplainsBatchPush() {
        assertEquals("⚠️ 正文 12 个增量全挤在 120ms 内到达 → 上游是「批量推」，不是真流式",
                StreamDiagText.burstDeltas(12, 120));
    }
}