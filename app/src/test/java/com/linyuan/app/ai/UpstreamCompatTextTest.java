package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r480：上游兼容降级与自我纠正诊断文案。 */
public class UpstreamCompatTextTest {

    @Test
    public void forgedAndFallbackLines() {
        assertEquals("最终答复里仍有伪造工具记录行 → 已清除",
                UpstreamCompatText.forgedLinesCleared());
        assertEquals("轮数用光仍无正文 → 撤掉工具带资料再要一次结论",
                UpstreamCompatText.noContentFallback());
        assertEquals("撤工具重问失败: boom", UpstreamCompatText.retryWithoutToolsFailed("boom"));
    }

    @Test
    public void streamOptionsRejectionKeepsSnippet() {
        assertEquals("上游拒绝 stream_options，摘掉后重发: HTTP 400",
                UpstreamCompatText.streamOptionsRejected("HTTP 400"));
    }

    @Test
    public void relayDegradationsKeepHttpCode() {
        assertEquals("中转不接受 stream_options，摘掉重试（用量回退为估算）: HTTP 400",
                UpstreamCompatText.relayStreamOptionsRejected(400));
        assertEquals("端点拒绝 tools 参数，本轮降级为纯对话: HTTP 422",
                UpstreamCompatText.toolsRejected(422));
    }

    @Test
    public void lazyNudgeKeepsRoundAndSnippet() {
        assertEquals("检测到『只说不做』(非流式，第 2 次)，追加执行提醒: 我这就打开",
                UpstreamCompatText.lazyNudge(2, "我这就打开"));
    }

    @Test
    public void groupRepeatKeepsCountAndSample() {
        String msg = UpstreamCompatText.groupRepeat(3, "重复 片段");
        assertEquals("检测到退化重复：3 次 × 重复 片段", msg);
        assertTrue(msg.startsWith("检测到退化重复："));
    }
}