package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r582：锁定上下文用量面板的九个行名。 */
public class TokenUsagePlanTextTest {

    @Test
    public void mainRows() {
        assertEquals("系统提示词", TokenUsagePlanText.systemPrompt());
        assertEquals("工具定义", TokenUsagePlanText.toolDefs());
        assertEquals("对话历史", TokenUsagePlanText.history());
        assertEquals("本条消息", TokenUsagePlanText.thisMessage());
    }

    @Test
    public void subRowsAndNote() {
        assertEquals("长期记忆块", TokenUsagePlanText.longTermBlock());
        assertEquals("基础提示词 / 知识库 / 规则", TokenUsagePlanText.basePromptBlock());
        assertEquals("手机感知", TokenUsagePlanText.awareness());
        assertEquals("自述块", TokenUsagePlanText.selfBlock());
        assertEquals("（本次知识库只做了关键词检索）", TokenUsagePlanText.keywordOnlyNote());
    }

    @Test
    public void panelChromeTexts() {
        assertEquals("计算中", TokenUsagePlanText.calculating());
        assertEquals("一次请求合计", TokenUsagePlanText.requestTotal());
        assertEquals("上限 ", TokenUsagePlanText.limitPrefix());
        assertEquals("剩余 ", TokenUsagePlanText.remainingPrefix());
        assertEquals("上次请求模型实报", TokenUsagePlanText.lastActual());
        assertEquals(" 暂无（还没发过请求）", TokenUsagePlanText.noneYet());
        assertEquals("校准估算", TokenUsagePlanText.calibrateHint());
    }

    @Test
    public void measuredDurationCarriesMillis() {
        assertEquals("用量实测耗时 1234ms", TokenUsagePlanText.measuredDuration(1234L));
    }
}