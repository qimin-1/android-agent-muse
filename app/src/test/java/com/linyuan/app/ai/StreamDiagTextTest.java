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
    public void burstDeltasExplainsBatchPush() {
        assertEquals("⚠️ 正文 12 个增量全挤在 120ms 内到达 → 上游是「批量推」，不是真流式",
                StreamDiagText.burstDeltas(12, 120));
    }
}