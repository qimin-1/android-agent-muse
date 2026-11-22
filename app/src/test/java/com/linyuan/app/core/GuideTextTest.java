package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 引导与降级提示的行为测试。 */
public class GuideTextTest {

    @Test
    public void sha1UnavailableIsExact() {
        assertEquals("（读取失败，可在电脑上执行 apksigner verify --print-certs 查看）",
                GuideText.sha1Unavailable());
    }

    @Test
    public void previewFailedKeepsMessage() {
        assertEquals("（生成预览失败：boom）", GuideText.previewFailed("boom"));
    }

    @Test
    public void previewFailedKeepsNullAsText() {
        assertEquals("（生成预览失败：null）", GuideText.previewFailed(null));
    }

    @Test
    public void noSuchSubagentKeepsNameAndList() {
        assertEquals("没有叫「小助手」的子智能体。可用的有：\nA、B",
                GuideText.noSuchSubagent("小助手", "A、B"));
    }

    @Test
    public void subagentMissingErrorJsonIsExact() {
        assertEquals("{\"success\":false,\"error\":\"没有这个子智能体\"}",
                GuideText.subagentMissingErrorJson());
    }

    @Test
    public void statsFailedKeepsMessage() {
        assertEquals("统计没跑起来：boom", GuideText.statsFailed("boom"));
    }

    @Test
    public void statsFailedKeepsNullAsText() {
        assertEquals("统计没跑起来：null", GuideText.statsFailed(null));
    }

    @Test
    public void batteryOptimizationHintIsExact() {
        assertEquals("请手动到 设置→电池→应用耗电管理 里把「lin渊」设为不限制",
                GuideText.batteryOptimizationHint());
    }
}