package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.ui.SubAgentLog;

import org.json.JSONObject;
import org.junit.Test;

/** 子智能体运行小工具：叙事判定、工具行计数、摘要截断、错误 JSON、上下文预算。 */
public class SubAgentBitsBehaviorTest {

    @Test
    public void shortOrNullOutputIsNotNarration() {
        assertFalse(SubAgentBits.looksLikeNarration(null));
        assertFalse(SubAgentBits.looksLikeNarration("I'll do it."));
    }

    @Test
    public void longOpenerWithoutReportMarkerIsNarration() {
        String body = "I'll open the page, read it, then summarize what matters for you. "
                + "Then I will check one more source and compare the two results.";
        assertTrue(SubAgentBits.looksLikeNarration(body));
        assertTrue(SubAgentBits.looksLikeNarration(
                "Let me start by listing every file in the folder and then I will read each of them one by one."));
        assertTrue(SubAgentBits.looksLikeNarration(
                "Sure, I can do that. First I will scan the whole log, then group the errors by module and count them."));
    }

    @Test
    public void reportMarkersCancelNarrationVerdict() {
        String doMarker = "I'll explain what happened. 做了什么：拉取页面并比对两条结果，发现版本号不一致。";
        assertFalse(SubAgentBits.looksLikeNarration(doMarker));
        String full = "I'll explain. 结果：两条结果版本号不一致，第二条是旧缓存。";
        assertFalse(SubAgentBits.looksLikeNarration(full));
        String half = "I'll explain. 结果: 只有一条可用，另一条超时。";
        assertFalse(SubAgentBits.looksLikeNarration(half));
    }

    @Test
    public void narrationCheckOnlyUsesTheHead() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            sb.append('x');
        }
        String body = sb.toString() + " I'll explain everything after this point in great detail.";
        assertFalse(SubAgentBits.looksLikeNarration(body));
    }

    @Test
    public void countsOnlyWrenchLines() {
        assertEquals(0, SubAgentBits.countLines(null));
        assertEquals(0, SubAgentBits.countLines("   "));
        assertEquals(0, SubAgentBits.countLines("普通一行\n再来一行"));
        assertEquals(2, SubAgentBits.countLines("🔧 web_search\n正文\n前缀 🔧 fetch_url"));
    }

    @Test
    public void briefCollapsesNewlinesAndTruncates() {
        assertEquals("", SubAgentBits.brief(null, 10));
        assertEquals("a b", SubAgentBits.brief("  a\nb  ", 10));
        assertEquals("1234567890", SubAgentBits.brief("1234567890", 10));
        assertEquals("1234567890…", SubAgentBits.brief("12345678901", 10));
    }

    @Test
    public void errIsJsonWithSuccessFalse() throws Exception {
        JSONObject o = new JSONObject(SubAgentBits.err("boom"));
        assertFalse(o.getBoolean("success"));
        assertEquals("boom", o.getString("error"));
    }

    @Test
    public void contextBudgetFallsBackOnlyWhenUnset() {
        assertEquals(SubAgentRunner.DEFAULT_CTX_TOKENS, SubAgentBits.ctxOf(null));
        SubAgentStore.Sub sub = new SubAgentStore.Sub();
        assertEquals(SubAgentRunner.DEFAULT_CTX_TOKENS, SubAgentBits.ctxOf(sub));
        sub.ctxTokens = 32000;
        assertEquals(32000, SubAgentBits.ctxOf(sub));
    }

    @Test
    public void nodeCarriesEveryField() {
        SubAgentLog.Node n = SubAgentBits.node("ACT", "判断", "动作", "结果", "备注");
        assertEquals("ACT", n.type);
        assertEquals("判断", n.judge);
        assertEquals("动作", n.action);
        assertEquals("结果", n.result);
        assertEquals("备注", n.remark);
    }

    @Test
    public void screenToolsRequireAnActualSubAgent() {
        assertFalse(SubAgentBits.usesScreenTools(null));
        SubAgentStore.Sub plain = new SubAgentStore.Sub();
        plain.tools = SubAgentStore.DEFAULT_TOOLS;
        assertFalse(SubAgentBits.usesScreenTools(plain));
    }

    @Test
    public void reportFramingStatesTheRules() {
        String framing = SubAgentBits.reportFraming();
        assertTrue(framing.contains("the user did NOT just speak to you"));
        assertTrue(framing.contains("do not dress it up as success"));
    }
}