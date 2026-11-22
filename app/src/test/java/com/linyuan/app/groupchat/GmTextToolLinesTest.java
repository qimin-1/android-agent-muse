package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 工具调用/返回行的行为测试。 */
public class GmTextToolLinesTest {

    @Test
    public void callLineWithoutArgsHasNoParentheses() {
        assertEquals("调用 web_search", GmText.toolCallLine("web_search", null));
        assertEquals("调用 web_search", GmText.toolCallLine("web_search", ""));
    }

    @Test
    public void callLineShowsArgSummary() {
        assertEquals("调用 web_search（query=天气）",
                GmText.toolCallLine("web_search", "query=天气"));
    }

    @Test
    public void callLineKeepsSummaryVerbatim() {
        assertEquals("调用 t（a（b））", GmText.toolCallLine("t", "a（b）"));
    }

    @Test
    public void resultLineWithoutSummaryHasNoColon() {
        assertEquals("✅ web_search 返回", GmText.toolResultLine("web_search", null));
        assertEquals("✅ web_search 返回", GmText.toolResultLine("web_search", ""));
    }

    @Test
    public void resultLineShowsSummary() {
        assertEquals("✅ web_search 返回：3 条结果",
                GmText.toolResultLine("web_search", "3 条结果"));
    }

    @Test
    public void resultLineKeepsMultilineSummary() {
        assertEquals("✅ t 返回：第一行\n第二行", GmText.toolResultLine("t", "第一行\n第二行"));
    }

    @Test
    public void callAndResultLinesDifferInPrefix() {
        assertEquals("调用 t", GmText.toolCallLine("t", null));
        assertEquals("✅ t 返回", GmText.toolResultLine("t", null));
    }

    @Test
    public void unknownToolNamesAreKeptVerbatim() {
        assertEquals("调用 未知（略）", GmText.toolCallLine("未知", "略"));
        assertEquals("✅ 未知 返回：ok", GmText.toolResultLine("未知", "ok"));
    }
}