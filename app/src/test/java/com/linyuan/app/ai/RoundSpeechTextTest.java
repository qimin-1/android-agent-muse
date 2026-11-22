package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RoundSpeechTextTest {

    @Test
    public void nullInputGivesEmptyResult() {
        RoundSpeechText.Result r = RoundSpeechText.parse(null);
        assertEquals("", r.speech);
        assertEquals("", r.thought);
        assertFalse(r.privateThinkingOnly);
    }

    @Test
    public void plainTextBecomesSpeech() {
        RoundSpeechText.Result r = RoundSpeechText.parse("我觉得这个方案可行。");
        assertEquals("我觉得这个方案可行。", r.speech);
        assertEquals("", r.thought);
    }

    @Test
    public void thinkAndSpeakTagsAreSplit() {
        RoundSpeechText.Result r = RoundSpeechText.parse("思考：先看看需求。发言：我同意这个方向。");
        assertEquals("先看看需求。", r.thought);
        assertEquals("我同意这个方向。", r.speech);
    }

    @Test
    public void thinkTagWithDeliverableHeadingSplitsInsideSegment() {
        String plan = "先梳理一下要点，再给结论。";
        StringBuilder body = new StringBuilder(plan);
        body.append("\n## 实施方案\n");
        for (int i = 0; i < 60; i++) body.append("细节行内容，用来把这一段撑过三百字。\n");
        RoundSpeechText.Result r = RoundSpeechText.parse("思考：" + body);
        assertTrue("计划部分应进思考", r.thought.startsWith(plan));
        assertTrue("成品部分应进发言", r.speech.startsWith("## 实施方案"));
    }

    @Test
    public void thinkSegmentWithFinalDraftCountsAsSpeech() {
        RoundSpeechText.Result r = RoundSpeechText.parse("思考：【终稿】这是最终方案。");
        assertEquals("", r.thought);
        assertEquals("【终稿】这是最终方案。", r.speech);
    }

    @Test
    public void thinkSegmentWithOptionsCountsAsSpeech() {
        RoundSpeechText.Result r = RoundSpeechText.parse("思考：选项：A 方案 | B 方案");
        assertTrue(r.speech.contains("选项："));
    }

    @Test
    public void leadBeforeFirstTagGoesToThought() {
        RoundSpeechText.Result r = RoundSpeechText.parse("先说明一下背景。发言：我的结论是这样。");
        assertEquals("先说明一下背景。", r.thought);
        assertEquals("我的结论是这样。", r.speech);
    }

    @Test
    public void multipleSpeakSegmentsAreJoined() {
        RoundSpeechText.Result r = RoundSpeechText.parse("发言：第一段。发言：第二段。");
        assertEquals("第一段。\n第二段。", r.speech);
    }

    @Test
    public void emptyTagSegmentsAreIgnored() {
        RoundSpeechText.Result r = RoundSpeechText.parse("发言：\n思考：");
        assertEquals("", r.speech);
        assertEquals("", r.thought);
    }

    @Test
    public void thinkingTagsAreStrippedBeforeParsing() {
        RoundSpeechText.Result r = RoundSpeechText.parse("<thinking>内部推理</thinking>发言：对外结论。");
        assertEquals("对外结论。", r.speech);
        assertFalse(r.speech.contains("内部推理"));
    }

    @Test
    public void toolOnlyThinkingIsMarkedPrivate() {
        String raw = "思考：先查一下资料 <tool_call name=\"web_search\">";
        RoundSpeechText.Result r = RoundSpeechText.parse(raw);
        assertTrue(r.privateThinkingOnly);
    }

    @Test
    public void publicSpeechIsNotPrivateEvenWithToolSyntax() {
        String raw = "思考：【终稿】结论如下 <tool_call>";
        RoundSpeechText.Result r = RoundSpeechText.parse(raw);
        assertFalse(r.privateThinkingOnly);
    }

    @Test
    public void hasNativeToolSyntaxDetectsBothForms() {
        assertTrue(RoundSpeechText.hasNativeToolSyntax("<tool_call name=\"x\">"));
        assertTrue(RoundSpeechText.hasNativeToolSyntax("DSML|tool_calls"));
        assertFalse(RoundSpeechText.hasNativeToolSyntax("普通文本"));
        assertFalse(RoundSpeechText.hasNativeToolSyntax(null));
    }

    @Test
    public void deliverableStartNeedsEnoughTail() {
        // 标题后只剩几十字 → 不算成品，整段留在思考里
        String shortBody = "计划说明。\n## 标题\n短内容";
        assertEquals(-1, RoundSpeechText.deliverableStartIn(shortBody));
    }

    @Test
    public void deliverableStartFindsLateHeading() {
        StringBuilder sb = new StringBuilder("计划说明。\n");
        for (int i = 0; i < 40; i++) sb.append("填充行内容。\n");
        sb.append("## 结论\n");
        // 标题之后必须有 >=300 字，才认成「成品从这里开始」
        for (int i = 0; i < 120; i++) sb.append("结论细节内容行。\n");
        int idx = RoundSpeechText.deliverableStartIn(sb.toString());
        assertTrue(idx > 0);
        assertTrue(sb.substring(idx).startsWith("## 结论"));
    }
}
