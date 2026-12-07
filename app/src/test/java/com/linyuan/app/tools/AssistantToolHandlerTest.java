package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/**
 * 助手对话的工具执行与「记忆」动作日志（AssistantToolHandler，0% → 实测）。
 *
 * <p>这一类只做两件事：把调用转给宿主、把记忆/子智能体类调用记成气泡里的「🧠记忆」行。
 * 契约是——失败的调用不进日志（除了子智能体创建/删除/更新会留一行失败说明），
 * 普通工具（搜索、浏览器）一条都不记。
 */
public class AssistantToolHandlerTest {

    private static final String OK = "{\"success\":true}";
    private static final String FAIL = "{\"success\":false,\"error\":\"x\"}";

    @Test
    public void noMemoryActionsMeansNoLog() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(OK), "a1");

        h.handle("web_search", new JSONObject().put("query", "q"));

        assertNull("普通工具不该产生记忆日志", h.memoryLog());
    }

    @Test
    public void subAgentCreateDeleteUpdateAreRecorded() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(OK), "a1");

        h.handle("manage_subagent", new JSONObject().put("action", "create").put("name", "预算助手"));
        h.handle("manage_subagent", new JSONObject().put("action", "delete").put("agent", "s9"));
        h.handle("manage_subagent", new JSONObject().put("action", "update").put("name", "报表助手"));

        String log = h.memoryLog();
        assertTrue(log, log.contains(AssistantToolText.subCreated("预算助手")));
        assertTrue(log, log.contains(AssistantToolText.subDeleted("s9")));
        assertTrue(log, log.contains(AssistantToolText.subUpdated("报表助手")));
    }

    @Test
    public void subAgentFailuresLeaveAFailureLine() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(FAIL), "a1");

        h.handle("manage_subagent", new JSONObject().put("action", "create").put("name", "甲"));
        h.handle("manage_subagent", new JSONObject().put("action", "delete").put("agent", "s1"));
        h.handle("manage_subagent", new JSONObject().put("action", "update").put("name", "乙"));

        String log = h.memoryLog();
        assertTrue(log, log.contains(AssistantToolText.subCreateFailed("甲")));
        assertTrue(log, log.contains(AssistantToolText.subDeleteFailed("s1")));
        assertTrue(log, log.contains(AssistantToolText.subUpdateFailed("乙")));
    }

    @Test
    public void dispatchingASubAgentIsRecordedEitherWay() throws Exception {
        AssistantToolHandler ok = new AssistantToolHandler(new FakeHost(OK), "a1");
        ok.handle("call_subagent", new JSONObject().put("agent", "s7"));
        assertTrue(ok.memoryLog().contains(AssistantToolText.subDispatched("s7")));

        AssistantToolHandler bad = new AssistantToolHandler(new FakeHost(FAIL), "a1");
        bad.handle("call_subagent", new JSONObject().put("agent", "s7"));
        assertTrue(bad.memoryLog().contains(AssistantToolText.subDispatchFailed("s7")));
    }

    @Test
    public void perceptionActionsMapToArchiveLines() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(OK), "a1");

        h.handle("perception", new JSONObject().put("action", "add").put("title", "预算档案"));
        h.handle("perception", new JSONObject().put("action", "update").put("title", "预算档案"));
        h.handle("perception", new JSONObject().put("action", "delete").put("id", 12));
        h.handle("perception", new JSONObject().put("action", "restore").put("archive_id", 3));
        h.handle("perception", new JSONObject().put("action", "read").put("id", 5));
        h.handle("perception", new JSONObject().put("action", "tree"));
        h.handle("perception", new JSONObject().put("action", "archive"));

        String log = h.memoryLog();
        assertTrue(log, log.contains(AssistantToolText.archiveAdded("预算档案")));
        assertTrue(log, log.contains(AssistantToolText.archiveUpdated("预算档案")));
        assertTrue(log, log.contains(AssistantToolText.archiveArchived(12)));
        assertTrue(log, log.contains(AssistantToolText.archiveRestored(3)));
        assertTrue(log, log.contains(AssistantToolText.archiveRead(5)));
        assertTrue(log, log.contains(AssistantToolText.archiveTree()));
        assertTrue(log, log.contains(AssistantToolText.archiveList()));
        assertEquals("七条动作七行", 7, log.split("\n").length);
    }

    @Test
    public void failedMemoryCallsAreDroppedSilently() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(FAIL), "a1");

        h.handle("manage_memory", new JSONObject().put("action", "add").put("content", "记一条"));
        h.handle("self_note", new JSONObject().put("action", "add").put("content", "自记一条"));
        h.handle("perception", new JSONObject().put("action", "add").put("title", "档案"));

        assertNull("失败不写日志", h.memoryLog());
    }

    @Test
    public void selfNotesAndMemoryListsAreLabelled() throws Exception {
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(OK), "a1");

        h.handle("self_note", new JSONObject().put("action", "add").put("content", "我说话直"));
        h.handle("self_note", new JSONObject().put("action", "replace")
                .put("old_text", "我说话直").put("content", "我说话很直"));
        h.handle("self_note", new JSONObject().put("action", "remove").put("old_text", "我说话很直"));
        h.handle("manage_memory", new JSONObject().put("action", "list"));

        String log = h.memoryLog();
        assertTrue(log, log.contains(AssistantToolText.noteAdded(true, "我说话直")));
        assertTrue(log, log.contains(AssistantToolText.noteReplaced(true, "我说话直", "我说话很直")));
        assertTrue(log, log.contains(AssistantToolText.noteRemoved(true, "我说话很直")));
        assertTrue(log, log.contains(AssistantToolText.memoryListed()));
    }

    @Test
    public void longTextIsBriefedAtTwentyFourChars() throws Exception {
        String longContent = "记".repeat(40);
        AssistantToolHandler h = new AssistantToolHandler(new FakeHost(OK), "a1");

        h.handle("manage_memory", new JSONObject().put("action", "add").put("content", longContent));

        String log = h.memoryLog();
        assertTrue("按 24 字截断: " + log, log.contains("记".repeat(24) + "…"));
        assertTrue(log, !log.contains("记".repeat(25) + "…"));
    }

    private static final class FakeHost implements ToolHost {
        private final String result;

        FakeHost(String result) {
            this.result = result;
        }

        @Override
        public String handleAllToolForAssistant(String name, JSONObject args) {
            return this.result;
        }

        @Override
        public String handleSubAgentTool(String agentId, JSONObject args) {
            return this.result;
        }

        @Override
        public String handleManageSubAgent(String agentId, JSONObject args) {
            return this.result;
        }
    }

}