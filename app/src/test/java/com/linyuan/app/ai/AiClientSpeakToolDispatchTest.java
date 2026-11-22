package com.linyuan.app.ai;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 锁住「群聊成员的一次工具调用」的分派行为（{@code AiClient.dispatchSpeakTool}）：
 * 本地工具就地处理（拉人 / 提问 / 收敛确认 / 沉默轮 / 反馈），联网与档案类交给 handler。
 *
 * 期望哈希是在**拆分前的旧代码**上算出来的：拆分只搬代码，返回文本、状态变化、
 * handler 调用都必须一字不差。
 *
 * <p>公开树把私有搜索服务名统一改成 {@code websearch}，因此这份快照哈希在公开树
 * 重新生成过一次；除该标签外，行为与私有树一致。
 */
public class AiClientSpeakToolDispatchTest {

    private static final String EXPECTED =
            "711d7e308cf8c421046c5cc2336026ffc686079df170d0cc0eb182f418153ec7";

    private long oldGap;
    private int oldPerMinute;

    @Before
    public void noThrottle() {
        oldGap = AiWebSearch.searchMinGapMs;
        oldPerMinute = AiWebSearch.searchPerMinute;
        // 限流会让单测睡到下一分钟，测之前先关掉
        AiWebSearch.searchMinGapMs = 0L;
        AiWebSearch.searchPerMinute = 0;
    }

    @After
    public void restore() {
        AiWebSearch.searchMinGapMs = oldGap;
        AiWebSearch.searchPerMinute = oldPerMinute;
    }

    /** 假的联网/档案通道：记录被调了哪些工具，按预设返回或抛错。 */
    private static final class FakeHandler implements AiClient.ToolHandler {
        final List<String> calls = new ArrayList<>();
        final String result;
        final boolean boom;

        FakeHandler(String result) {
            this(result, false);
        }

        FakeHandler(String result, boolean boom) {
            this.result = result;
            this.boom = boom;
        }

        @Override
        public String handle(String name, JSONObject arguments) throws Exception {
            calls.add(name + "|" + arguments);
            if (boom) throw new IllegalStateException("boom");
            return result;
        }
    }

    private interface Case {
        String run() throws Exception;
    }

    private static String sha(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static JSONObject args(String... kv) throws Exception {
        JSONObject o = new JSONObject();
        for (int i = 0; i + 1 < kv.length; i += 2) o.put(kv[i], kv[i + 1]);
        return o;
    }

    private static String stateText(AiClient.SpeakToolState st) {
        StringBuilder sb = new StringBuilder();
        sb.append("q=").append(st.questions.size());
        for (AiClient.GmQuestion q : st.questions) {
            sb.append("|").append(q.text).append("~").append(q.multi).append("~").append(q.options);
        }
        sb.append(";pulled=").append(st.pulled);
        sb.append(";reasons=").append(st.pullReasons);
        sb.append(";fb=").append(st.feedback.size());
        for (AiClient.GmFeedbackItem f : st.feedback) {
            sb.append("|").append(f.category).append("~").append(f.title)
                    .append("~").append(f.detail).append("~").append(f.context);
        }
        sb.append(";confirmed=").append(st.confirmed);
        sb.append(";passed=").append(st.passedRound);
        sb.append(";reason=").append(st.passReason);
        sb.append(";newSearch=").append(st.viaNewSearch);
        sb.append(";fetchAll=").append(st.fetchToolCount);
        sb.append(";fetchRound=").append(st.fetchInThisRound);
        sb.append(";otherTool=").append(st.roundHadOtherTool);
        return sb.toString();
    }

    private static String run(String label, String tool, JSONObject a, String roster,
                              AiClient.ToolHandler handler, AiClient.SpeakToolState st) throws Exception {
        String r = AiClient.dispatchSpeakTool(tool, a, st, handler, roster, new AtomicBoolean(false));
        String hc = (handler instanceof FakeHandler)
                ? String.join(";", ((FakeHandler) handler).calls) : "-";
        return label + "|" + r + "|" + stateText(st) + "|" + hc;
    }

    private static List<Case> cases() {
        List<Case> cs = new ArrayList<>();

        // ---- pull_expert：拉人 ----
        cs.add(() -> run("pull_ok", "pull_expert", args("name", "Alice", "reason", "他懂这个"),
                "Alice\nBob", new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("pull_no_name", "pull_expert", args("reason", "没有名字"),
                "Alice\nBob", new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("pull_not_in_roster", "pull_expert", args("name", "Zed"),
                "Alice\nBob", new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> {
            AiClient.SpeakToolState st = new AiClient.SpeakToolState();
            st.pulled.add("Alice");
            return run("pull_dup", "pull_expert", args("name", "Alice"),
                    "Alice\nBob", new FakeHandler("X"), st);
        });
        cs.add(() -> {
            AiClient.SpeakToolState st = new AiClient.SpeakToolState();
            for (int i = 0; i < 5; i++) st.pulled.add("P" + i);
            return run("pull_limit", "pull_expert", args("name", "Alice"),
                    "Alice\nBob", new FakeHandler("X"), st);
        });
        cs.add(() -> run("pull_no_reason", "pull_expert", args("name", "Bob"),
                "Alice\nBob", new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("pull_with_aside", "pull_expert", args("name", "Alice（别让用户等太久）"),
                "Alice\nBob", new FakeHandler("X"), new AiClient.SpeakToolState()));

        // ---- ask_user：提问 ----
        cs.add(() -> run("ask_ok", "ask_user", args("question", "选哪个？", "options", "甲，乙"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("ask_empty", "ask_user", args("question", ""),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> {
            AiClient.SpeakToolState st = new AiClient.SpeakToolState();
            for (int i = 0; i < 8; i++) st.questions.add(new AiClient.GmQuestion("Q" + i));
            return run("ask_limit", "ask_user", args("question", "再来一个"),
                    null, new FakeHandler("X"), st);
        });
        cs.add(() -> {
            JSONObject o = args("question", "多选", "options", "甲，乙");
            o.put("multi", true);
            return run("ask_multi", "ask_user", o, null, new FakeHandler("X"),
                    new AiClient.SpeakToolState());
        });
        cs.add(() -> run("ask_one_option", "ask_user", args("question", "单选", "options", "只有一个"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));

        // ---- confirm_convergence：收敛确认（走 handler） ----
        cs.add(() -> run("conv_ok", "confirm_convergence", args(),
                null, new FakeHandler("{\"success\":true}"), new AiClient.SpeakToolState()));
        cs.add(() -> run("conv_fail", "confirm_convergence", args(),
                null, new FakeHandler("{\"success\":false,\"error\":\"不行\"}"), new AiClient.SpeakToolState()));
        cs.add(() -> run("conv_no_handler", "confirm_convergence", args(),
                null, null, new AiClient.SpeakToolState()));
        cs.add(() -> run("conv_boom", "confirm_convergence", args(),
                null, new FakeHandler("", true), new AiClient.SpeakToolState()));
        cs.add(() -> run("conv_empty_result", "confirm_convergence", args(),
                null, new FakeHandler(""), new AiClient.SpeakToolState()));

        // ---- pass_round：沉默轮 ----
        cs.add(() -> run("pass_ok", "pass_round", args("reason", "这一轮我没话说"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("pass_no_reason", "pass_round", args(),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));

        // ---- report_to_user：反馈 ----
        cs.add(() -> run("report_ok", "report_to_user",
                args("category", "bug", "title", "标题", "detail", "细节", "context", "第3轮"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("report_empty", "report_to_user", args("category", "issue"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("report_title_from_detail", "report_to_user",
                args("category", "issue", "detail", "一二三四五六七八九十一二三四五六七八九十一二三四五六七八九十"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> {
            AiClient.SpeakToolState st = new AiClient.SpeakToolState();
            for (int i = 0; i < 5; i++) st.feedback.add(new AiClient.GmFeedbackItem("issue", "t", "d", "c"));
            return run("report_limit", "report_to_user", args("title", "再来一条", "detail", "d"),
                    null, new FakeHandler("X"), st);
        });
        cs.add(() -> run("report_category_cn", "report_to_user",
                args("category", "建议改进", "title", "**加粗标题**", "detail", "细节"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));
        cs.add(() -> run("report_category_empty", "report_to_user",
                args("title", "标题", "detail", "细节"),
                null, new FakeHandler("X"), new AiClient.SpeakToolState()));

        // ---- 其余工具：交给 handler ----
        cs.add(() -> run("web_fallback", "web_search", args("query", "天气"),
                null, new FakeHandler("WEB"), new AiClient.SpeakToolState()));
        cs.add(() -> run("websearch_fallback", "websearch", args("query", "天气"),
                null, new FakeHandler("TOK"), new AiClient.SpeakToolState()));
        cs.add(() -> run("fetch_url_counts", "fetch_url", args("url", "http://x"),
                null, new FakeHandler("FETCH"), new AiClient.SpeakToolState()));
        cs.add(() -> run("search_archive_counts", "search_user_archive", args("keyword", "k"),
                null, new FakeHandler("SA"), new AiClient.SpeakToolState()));
        cs.add(() -> run("fetch_archive_counts", "fetch_user_archive", args("demand_id", "1"),
                null, new FakeHandler("FA"), new AiClient.SpeakToolState()));
        cs.add(() -> run("no_handler_web", "web_search", args("query", "天气"),
                null, null, new AiClient.SpeakToolState()));
        cs.add(() -> run("handler_null_result", "web_search", args("query", "天气"),
                null, new FakeHandler(null), new AiClient.SpeakToolState()));
        cs.add(() -> run("handler_boom", "web_search", args("query", "天气"),
                null, new FakeHandler("", true), new AiClient.SpeakToolState()));

        // ---- 参数不是合法 JSON ----
        cs.add(() -> run("broken_args", "web_search",
                args("__args_parse_error__", "{不是合法JSON"),
                null, new FakeHandler("WEB"), new AiClient.SpeakToolState()));
        cs.add(() -> run("broken_args_pull", "pull_expert",
                args("__args_parse_error__", "x"),
                "Alice", new FakeHandler("X"), new AiClient.SpeakToolState()));

        return cs;
    }

    @Test
    public void dispatchBehaviourIsStable() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Case c : cases()) sb.append(c.run()).append('\n');
        String text = sb.toString();
        String hash = sha(text);
        assertEquals("hash=" + hash + "\n" + text, EXPECTED, hash);
    }

    /** 几条关键结果单独钉住，失败时一眼能看出是哪个分支变了。 */
    @Test
    public void keyOutcomesAreStable() throws Exception {
        AiClient.SpeakToolState st = new AiClient.SpeakToolState();
        String r = AiClient.dispatchSpeakTool("pull_expert", args("name", "Alice", "reason", "r"),
                st, new FakeHandler("X"), "Alice\nBob", new AtomicBoolean(false));
        assertTrue(r.contains("\"success\":true"));
        assertTrue(r.contains("已安排把 Alice"));
        assertEquals(1, st.pulled.size());
        assertEquals("r", st.pullReasons.get("Alice"));

        st = new AiClient.SpeakToolState();
        r = AiClient.dispatchSpeakTool("ask_user", args("question", "选哪个？", "options", "甲，乙"),
                st, new FakeHandler("X"), null, new AtomicBoolean(false));
        assertTrue(r.contains("\"success\":true"));
        assertEquals(1, st.questions.size());
        assertEquals(2, st.questions.get(0).options.size());

        st = new AiClient.SpeakToolState();
        r = AiClient.dispatchSpeakTool("confirm_convergence", args(),
                st, new FakeHandler("{\"success\":true}"), null, new AtomicBoolean(false));
        assertEquals("{\"success\":true}", r);
        assertTrue(st.confirmed);

        st = new AiClient.SpeakToolState();
        r = AiClient.dispatchSpeakTool("fetch_url", args("url", "http://x"),
                st, new FakeHandler("FETCH"), null, new AtomicBoolean(false));
        assertEquals("FETCH", r);
        assertEquals(1, st.fetchToolCount);
        assertEquals(1, st.fetchInThisRound);
        assertTrue(!st.roundHadOtherTool);
    }
}
