package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.SubAgentStore;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 子 Agent 的工具回执与摘要（AgentToolHandler，0% → 实测）。
 *
 * <p>这一层决定子 Agent 交回给主助手的「我在外面做了什么」：搜索结果、抓到的正文各自截断后进摘要，
 * 失败调用要计数并在摘要行前面写「没做成」，摘要整体还有预算上限；系统提示词则必须带上角色、
 * 工作要求和四段回报格式。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AgentToolHandlerTest {

    @Test
    public void searchResultBecomesDigestLines() throws Exception {
        FakeHost host = new FakeHost("{\"success\":true,\"results\":["
                + "{\"title\":\"预算指南\",\"date\":\"2026-01-01\",\"url\":\"https://a.example\",\"snippet\":\"摘要一\"},"
                + "{\"title\":\"预算模板\",\"date\":\"\",\"url\":\"https://b.example\",\"snippet\":\"\"}]}");
        AgentToolHandler h = new AgentToolHandler(host);
        JSONObject args = new JSONObject().put("query", "预算");

        h.handle("web_search", args);

        String d = h.digest();
        assertTrue(d.contains("[Search: 预算]"));
        assertTrue(d.contains("- 预算指南"));
        assertTrue(d.contains(" 2026-01-01 https://a.example"));
        assertTrue(d.contains("摘要一"));
        assertTrue(d.contains("- 预算模板"));
        assertTrue("空 snippet 不写那行", !d.contains("  \n"));
        assertEquals(0, h.failedCount());
        assertTrue(h.searchDigests().get(0).contains("联网搜索"));
        assertTrue(h.searchDigests().get(0).contains("（预算）"));
    }

    @Test
    public void longSnippetIsTruncatedAtSixHundred() throws Exception {
        String longSnippet = "摘".repeat(700);
        FakeHost host = new FakeHost("{\"results\":[{\"title\":\"t\",\"snippet\":\"" + longSnippet + "\"}]}");
        AgentToolHandler h = new AgentToolHandler(host);

        h.handle("web_search", new JSONObject().put("query", "q"));

        String d = h.digest();
        assertTrue("超长片段要截断", d.contains("…"));
        assertFalse("未截断的 700 字不许整段进摘要", d.contains("摘".repeat(650)));
    }

    @Test
    public void fetchedTextKeepsUrlAndTruncates() throws Exception {
        String text = "正".repeat(4000);
        FakeHost host = new FakeHost(new JSONObject().put("text", text)
                .put("url", "https://c.example").toString());
        AgentToolHandler h = new AgentToolHandler(host);

        h.handle("fetch_url", new JSONObject());

        String d = h.digest();
        assertTrue(d.contains("[Fetched: https://c.example]"));
        assertTrue(d.contains("…"));
        assertFalse(d.contains("正".repeat(3500)));
    }

    @Test
    public void browserReadFallsBackToContentField() throws Exception {
        AgentToolHandler h = new AgentToolHandler(new FakeHost("{\"content\":\"页面正文\"}"));

        h.handle("browser_read", new JSONObject());

        assertTrue(h.digest().contains("[Page content]"));
        assertTrue(h.digest().contains("页面正文"));
    }

    @Test
    public void genericToolUsesMessageInsteadOfRawJson() throws Exception {
        AgentToolHandler h = new AgentToolHandler(
                new FakeHost("{\"message\":\"已写入文档\",\"success\":true}"));

        h.handle("write_doc", new JSONObject());

        String d = h.digest();
        assertTrue(d.contains("[write_doc]"));
        assertTrue(d.contains("已写入文档"));
        assertFalse("有 message 就不要把整段 JSON 塞进摘要", d.contains("\"success\":true"));
    }

    @Test
    public void failuresAreCountedAndMarked() throws Exception {
        AgentToolHandler h = new AgentToolHandler(new FakeHost("{\"success\":false,\"error\":\"没权限\"}"));

        h.handle("read_file", new JSONObject());

        assertEquals(1, h.failedCount());
        assertTrue(h.searchDigests().get(0).startsWith("没做成："));
        assertFalse("失败调用不进正文摘要", h.digest().contains("没权限"));
    }

    @Test
    public void emptyResultIsIgnoredEntirely() throws Exception {
        AgentToolHandler h = new AgentToolHandler(new FakeHost(""));

        h.handle("web_search", new JSONObject());

        assertEquals(0, h.failedCount());
        assertEquals(0, h.searchDigests().size());
        assertEquals("", h.digest());
    }

    @Test
    public void digestIsCappedToItsBudget() throws Exception {
        AgentToolHandler h = new AgentToolHandler(new FakeHost("{\"message\":\"正文\"}"));
        h.digestCap = 10;
        h.handle("write_doc", new JSONObject());

        String d = h.digest();
        assertTrue(d, d.endsWith("…(more follows, truncated)"));
        assertTrue("只保留预算内的内容: " + d, d.startsWith("[write_doc"));
    }

    @Test
    public void firstArgumentIsBriefedAndTrimmed() throws Exception {
        JSONObject args = new JSONObject().put("a", "").put("b", "x".repeat(50));
        AgentToolHandler h = new AgentToolHandler(new FakeHost("{\"success\":true}"));

        h.handle("write_doc", args);

        String entry = h.searchDigests().get(0);
        assertTrue("第一个非空参数按 40 字截断: " + entry, entry.contains("x".repeat(40) + "…"));
        assertFalse(entry.contains("x".repeat(41) + "…"));
    }

    @Test
    public void systemPromptCarriesRoleWorkAndReportContract() {
        SubAgentStore.Sub sub = new SubAgentStore.Sub();
        sub.name = "预算助手";
        sub.purpose = "只做预算核对";
        sub.prompt = "每日汇总差额";
        sub.promptAppend = "差额超过 1 万要标红";

        String prompt = AgentToolHandler.buildSystemPrompt(sub, Arrays.asList("web_search"));

        assertTrue(prompt.contains("预算助手"));
        assertTrue(prompt.contains("[Your role]"));
        assertTrue(prompt.contains("只做预算核对"));
        assertTrue(prompt.contains("每日汇总差额"));
        assertTrue(prompt.contains("差额超过 1 万要标红"));
        assertTrue("四段回报格式必须在", prompt.contains(SubAgentPromptText.reportLine1()));
        assertTrue(prompt.contains("You **must end with a conclusion**"));
        assertFalse("有工具就不许说「没有工具」", prompt.contains("You have no tools"));
    }

    @Test
    public void systemPromptSaysSoWhenNoToolsAreGranted() {
        SubAgentStore.Sub sub = new SubAgentStore.Sub();
        sub.name = "空手助手";

        assertTrue(AgentToolHandler.buildSystemPrompt(sub, Collections.<String>emptyList())
                .contains("You have no tools"));
        assertTrue(AgentToolHandler.buildSystemPrompt(sub, null)
                .contains("You have no tools"));
    }

    private static final class FakeHost implements SubAgentHost {
        private final String result;

        FakeHost(String result) {
            this.result = result;
        }

        @Override
        public Context context() {
            return RuntimeEnvironment.getApplication();
        }

        @Override
        public JSONArray buildAssistantTools() {
            return new JSONArray();
        }

        @Override
        public AppSettings buildAssistantSettings(String model, String baseUrl, String apiKey,
                                                 int thinkLevel) {
            return new AppSettings();
        }

        @Override
        public String buildAssistantPrompt(String queryText, String rolePrompt) {
            return "";
        }

        @Override
        public String buildAssistantPrompt(String queryText) {
            return "";
        }

        @Override
        public String buildAssistantSubAgentBlock(String agentId) {
            return "";
        }

        @Override
        public String handleAllToolForAssistant(String name, JSONObject args) {
            return this.result;
        }

        @Override
        public String handleSubAgentTool(String agentId, JSONObject args) {
            return "";
        }

        @Override
        public String handleManageSubAgent(String agentId, JSONObject args) {
            return "";
        }
    }
}