package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/**
 * 群聊成员的工具分发：本地工具（拉人/提问/收敛/沉默/反馈）不落到 handler，
 * 联网类工具交给 handler；计数与副作用都写在 SpeakToolState 上。
 */
public class SpeakToolDispatchTest {

    private static JSONObject args(String json) {
        try { return new JSONObject(json); } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static AiClient.ToolHandler echo(final String reply) {
        return (name, a) -> reply;
    }

    @Test public void pullExpertRejectsEmptyName() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("pull_expert", args("{}"), st, echo("hit"), "张三\n李四", null);
        assertTrue(r.contains("name 参数不能为空"));
        assertTrue(st.pulled.isEmpty());
        assertTrue("本地工具不应落到 handler", st.roundHadOtherTool);
    }

    @Test public void pullExpertRejectsNameOutsideList() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("pull_expert", args("{\"name\":\"王五\"}"), st,
                echo("hit"), "张三\n李四", null);
        assertTrue(r.contains("名单里没有"));
        assertTrue(st.pulled.isEmpty());
    }

    @Test public void pullExpertRecordsNameAndReason() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("pull_expert",
                args("{\"name\":\"李四\",\"reason\":\"他负责这块\"}"), st, echo("hit"), "张三\n李四", null);
        assertTrue(r.contains("\"success\":true"));
        assertEquals(1, st.pulled.size());
        assertEquals("李四", st.pulled.get(0));
        assertEquals("他负责这块", st.pullReasons.get("李四"));
    }

    @Test public void pullExpertDeduplicatesAndCapsAtFive() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        st.pulled.add("李四");
        assertTrue(AiClient.dispatchSpeakTool("pull_expert", args("{\"name\":\"李四\"}"), st,
                echo("hit"), "李四", null).contains("已经在你要拉的名单里"));

        AiClient.SpeakToolState cap = new AiClient.SpeakToolState();
        cap.pulled.addAll(java.util.Arrays.asList("a", "b", "c", "d", "e"));
        String r = AiClient.dispatchSpeakTool("pull_expert", args("{\"name\":\"f\"}"), cap,
                echo("hit"), "a\nb\nc\nd\ne\nf", null);
        assertTrue(r.contains("拉人过多"));
        assertEquals(5, cap.pulled.size());
    }

    @Test public void askUserRequiresQuestionText() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        assertTrue(AiClient.dispatchSpeakTool("ask_user", args("{}"), st, echo("hit"), "", null)
                .contains("question 参数不能为空"));
        assertTrue(st.questions.isEmpty());
    }

    @Test public void askUserRecordsQuestionAndOptions() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("ask_user",
                args("{\"question\":\"用哪个方案？\",\"options\":\"A|B\",\"multi\":true}"),
                st, echo("hit"), "", null);
        assertTrue(r.contains("\"success\":true"));
        assertEquals(1, st.questions.size());
        assertEquals("用哪个方案？", st.questions.get(0).text);
        assertEquals(2, st.questions.get(0).options.size());
        assertTrue(st.questions.get(0).multi);
    }

    @Test public void askUserCapsAtEight() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        for (int i = 0; i < 8; i++) st.questions.add(new AiClient.GmQuestion("q" + i));
        String r = AiClient.dispatchSpeakTool("ask_user", args("{\"question\":\"第9个\"}"),
                st, echo("hit"), "", null);
        assertTrue(r.contains("提问过多"));
        assertEquals(8, st.questions.size());
    }

    @Test public void confirmConvergenceMarksConfirmedOnlyOnSuccess() {
        AiClient.SpeakToolState ok = new AiClient.SpeakToolState();
        AiClient.dispatchSpeakTool("confirm_convergence", args("{}"), ok,
                echo("{\"success\":true}"), "", null);
        assertTrue(ok.confirmed);

        AiClient.SpeakToolState fail = new AiClient.SpeakToolState();
        AiClient.dispatchSpeakTool("confirm_convergence", args("{}"), fail,
                echo("{\"success\":false}"), "", null);
        assertFalse(fail.confirmed);
    }

    @Test public void confirmConvergenceWithoutHandlerReportsError() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("confirm_convergence", args("{}"), st, null, "", null);
        assertTrue(r.contains("error"));
        assertFalse(st.confirmed);
    }

    @Test public void passRoundMarksSilentAndKeepsReason() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("pass_round", args("{\"reason\":\"本轮没新东西\"}"),
                st, echo("hit"), "", null);
        assertTrue(r.contains("\"success\":true"));
        assertTrue(st.passedRound);
        assertEquals("本轮没新东西", st.passReason);
    }

    @Test public void reportToUserDerivesTitleFromDetail() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String detail = "这是一条很长很长的反馈内容，用来验证标题会被截断到三十个字符以内";
        AiClient.dispatchSpeakTool("report_to_user",
                args("{\"detail\":\"" + detail + "\",\"category\":\"bug\"}"), st, echo("hit"), "", null);
        assertEquals(1, st.feedback.size());
        assertEquals("bug", st.feedback.get(0).category);
        assertTrue(st.feedback.get(0).title.endsWith("…"));
        assertTrue(st.feedback.get(0).title.length() <= 31);
    }

    @Test public void reportToUserRejectsEmptyAndCapsAtFive() {
        AiClient.SpeakToolState empty = new AiClient.SpeakToolState();
        assertTrue(AiClient.dispatchSpeakTool("report_to_user", args("{}"), empty,
                echo("hit"), "", null).contains("不能同时为空"));

        AiClient.SpeakToolState cap = new AiClient.SpeakToolState();
        for (int i = 0; i < 5; i++) {
            cap.feedback.add(new AiClient.GmFeedbackItem("issue", "t" + i, "d" + i, ""));
        }
        assertTrue(AiClient.dispatchSpeakTool("report_to_user", args("{\"title\":\"再来一条\"}"),
                cap, echo("hit"), "", null).contains("反馈过多"));
        assertEquals(5, cap.feedback.size());
    }

    @Test public void brokenArgsNeverReachHandler() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        JSONObject broken = args("{}");
        try { broken.put("__args_parse_error__", "{oops"); } catch (Exception ignored) { }
        String r = AiClient.dispatchSpeakTool("fetch_url", broken, st, echo("SHOULD_NOT_RUN"), "", null);
        assertTrue(r.contains("不是合法 JSON"));
        assertFalse(r.contains("SHOULD_NOT_RUN"));
        assertEquals("坏参数也算一次抓取尝试", 1, st.fetchToolCount);
    }

    @Test public void fetchToolsIncrementCounterAndDoNotMarkOtherTool() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        AiClient.dispatchSpeakTool("fetch_url", args("{}"), st, echo("{\"ok\":1}"), "", null);
        assertEquals(1, st.fetchToolCount);
        assertEquals(1, st.fetchInThisRound);
        assertFalse(st.roundHadOtherTool);

        AiClient.SpeakToolState st2 = new AiClient.SpeakToolState();
        AiClient.dispatchSpeakTool("search_user_archive", args("{}"), st2, echo("{\"ok\":1}"), "", null);
        AiClient.dispatchSpeakTool("fetch_user_archive", args("{}"), st2, echo("{\"ok\":1}"), "", null);
        assertEquals(2, st2.fetchToolCount);
        assertFalse(st2.roundHadOtherTool);
    }

    @Test public void otherToolsMarkRoundAndGoToHandler() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("web_search", args("{\"q\":\"x\"}"), st,
                (name, a) -> "{\"result\":\"" + name + "\"}", "", null);
        assertTrue(r.contains("web_search"));
        assertTrue(st.roundHadOtherTool);
        assertEquals(0, st.fetchToolCount);
    }

    @Test public void handlerExceptionBecomesErrorJson() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("web_search", args("{}"), st,
                (name, a) -> { throw new Exception("boom"); }, "", null);
        assertTrue(r.contains("error"));
        assertTrue(r.contains("boom"));
    }

    @Test public void missingHandlerReturnsErrorForNetworkTools() {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("web_search", args("{}"), st, null, "", null);
        assertTrue(r.contains("没有配置联网工具"));
    }
}
