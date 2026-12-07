package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * 锁住主助手「非流式 + 工具」这条链路里被拆出去的那几段纯逻辑：
 * 消息装配、请求体装配、工具轮、纠正回灌、最终答复与兜底结果。
 *
 * 期望哈希是在**拆分前的旧代码**上算出来的 —— 那时这几段还写在
 * chatWithTools 里，拆完之后同样输入必须得到一字不差的结果。
 */
public class AiClientChatToolsSnapshotTest {

    private static final String EXPECTED =
            "9aebeff30cba6ef5552e71d030958dbe273220b69bcafe0e63ee6e1a5a1f5c69";

    @Test
    public void chatToolsPartsAreStable() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Object[] s : scenarios()) {
            sb.append(runScenario(s));
            sb.append('\n');
        }
        String hash = sha(sb.toString());
        assertEquals(EXPECTED, hash);
    }

    /** 一组场景的输出：请求消息、请求体、工具轮、纠正回灌、最终答复、兜底结果。 */
    private static String runScenario(Object[] s) throws Exception {
        String systemPrompt = (String) s[0];
        List<AppDatabase.MessageItem> history = (List<AppDatabase.MessageItem>) s[1];
        String userText = (String) s[2];
        String imageBase64Png = (String) s[3];
        AppSettings settings = (AppSettings) s[4];
        JSONArray tools = (JSONArray) s[5];
        boolean sendTools = (Boolean) s[6];
        JSONObject message = (JSONObject) s[7];
        JSONArray toolCalls = (JSONArray) s[8];
        AiClient.ToolHandler handler = (AiClient.ToolHandler) s[9];
        String content = (String) s[10];
        String toolLog = (String) s[11];
        String lastReasoning = (String) s[12];
        String reasoning = (String) s[13];
        int nudgedThisTurn = (Integer) s[14];
        StringBuilder contentAll = (StringBuilder) s[15];

        StringBuilder sb = new StringBuilder();

        JSONArray messages = (JSONArray) call("buildChatMessages",
                new Class<?>[]{String.class, List.class, String.class, String.class},
                new Object[]{systemPrompt, history, userText, imageBase64Png});
        sb.append(messages.toString()).append('\n');

        JSONObject body = (JSONObject) call("buildChatBody",
                new Class<?>[]{AppSettings.class, JSONArray.class, JSONArray.class, boolean.class},
                new Object[]{settings, messages, tools, sendTools});
        sb.append(body.toString()).append('\n');

        Object round = call("runToolRoundSync",
                new Class<?>[]{AppSettings.class, JSONArray.class, JSONArray.class, JSONObject.class,
                        StringBuilder.class, String.class, String.class, AiClient.ToolHandler.class},
                new Object[]{settings, messages, toolCalls, message, contentAll, toolLog, lastReasoning, handler});
        toolLog = field(round, "toolLog");
        lastReasoning = field(round, "lastReasoning");
        sb.append(toolLog).append('|').append(lastReasoning).append('|')
                .append(contentAll.toString()).append('|').append(messages.toString()).append('\n');

        nudgedThisTurn = (Integer) call("nudgeAnnouncement",
                new Class<?>[]{JSONArray.class, StringBuilder.class, String.class, int.class},
                new Object[]{messages, contentAll, content, nudgedThisTurn});
        sb.append(nudgedThisTurn).append('|').append(contentAll.toString()).append('|')
                .append(messages.toString()).append('\n');

        AiClient.ChatResult r = (AiClient.ChatResult) call("buildChatResult",
                new Class<?>[]{String.class, StringBuilder.class, String.class, String.class, String.class},
                new Object[]{content, contentAll, reasoning, lastReasoning, toolLog});
        sb.append(r.content).append('|').append(r.reasoning)
                .append('|').append(r.toolLog).append('\n');

        AiClient.ChatResult fallback = (AiClient.ChatResult) call("buildChatFallback",
                new Class<?>[]{StringBuilder.class, String.class, String.class},
                new Object[]{contentAll, lastReasoning, toolLog});
        sb.append(fallback.content).append('|').append(fallback.reasoning)
                .append('|').append(fallback.toolLog).append('\n');
        return sb.toString();
    }

    private static Object call(String name, Class<?>[] types, Object[] args) throws Exception {
        Method m;
        try { m = AiClient.class.getDeclaredMethod(name, types); }
        catch (NoSuchMethodException e1) {
            try {
                m = Class.forName("com.linyuan.app.ai.AiStreamIo").getDeclaredMethod(name, types);
            } catch (NoSuchMethodException e2) {
                try {
                    m = Class.forName("com.linyuan.app.ai.AiChatStream").getDeclaredMethod(name, types);
                } catch (NoSuchMethodException e3) {
                    m = Class.forName("com.linyuan.app.ai.AiChatSync").getDeclaredMethod(name, types);
                }
            }
        }
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    private static String field(Object obj, String name) throws Exception {
        Field f = obj.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return (String) f.get(obj);
    }

    private static List<Object[]> scenarios() {
        List<Object[]> out = new ArrayList<>();

        AppSettings s1 = settings("r134-m1", "8000", "0.5", "1.0", -1, false, false);
        out.add(new Object[]{"系统提示一", null, "你好", null, s1, null, false,
                emptyMessage(), emptyCalls(), handler(), "普通回答", "", "", "", 0, new StringBuilder()});

        List<AppDatabase.MessageItem> hist = new ArrayList<>();
        hist.add(new AppDatabase.MessageItem(1L, "user", "之前问过什么", null, 0L));
        hist.add(new AppDatabase.MessageItem(2L, "assistant", "之前的回答", null, 0L));
        AppSettings s2 = settings("r134-m2", "16000", "0.3", "0.9", 2, true, true);
        JSONArray tools = new JSONArray();
        try {
            tools.put(new JSONObject().put("type", "function")
                    .put("function", new JSONObject().put("name", "web_search")));
        } catch (Exception ignored) { }
        out.add(new Object[]{"系统提示二", hist, "看这张图", "QUJD", s2, tools, true,
                toolMessage("这一轮我想先查一下资料再回答。", 2), toolCalls(2), handler(),
                "被截断的一段话", "有工具日志", "上轮思考", "", 1, new StringBuilder("之前的内容")});

        AppSettings s3 = settings("r134-m3", "4000", "0.7", "0.8", 0, false, false);
        out.add(new Object[]{"系统提示三", null, "第三个", null, s3, new JSONArray(), true,
                toolMessage("", 1), toolCalls(1), handler(),
                "正常内容\n〔我当时查到的资料〕\n更多内容", "", "", "本轮思考", 0, new StringBuilder()});

        AppSettings s4 = settings("r134-m4", "1000", "0.1", "0.2", 3, true, true);
        out.add(new Object[]{"系统提示四", hist, "第四个", null, s4, tools, true,
                emptyMessage(), emptyCalls(), handler(),
                "我已经发出去了", "type", "", "", 0, new StringBuilder("前缀内容")});

        AppSettings s5 = settings("r134-m5", "2000", "0.5", "1.0", -1, true, false);
        out.add(new Object[]{"", null, "", "  ", s5, null, false,
                emptyMessage(), emptyCalls(), handler(),
                "", null, "", "", 0, new StringBuilder("前缀")});

        return out;
    }

    private static JSONArray emptyCalls() {
        return new JSONArray();
    }

    private static JSONObject emptyMessage() {
        try {
            return new JSONObject().put("role", "assistant").put("content", "");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static JSONObject toolMessage(String content, int callCount) {
        try {
            JSONObject m = new JSONObject().put("role", "assistant").put("content", content);
            m.put("tool_calls", toolCalls(callCount));
            return m;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static JSONArray toolCalls(int count) {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < count; i++) {
                JSONObject fn = new JSONObject().put("name", i == 0 ? "web_search" : "fetch_url")
                        .put("arguments", "{\"q\":\"第" + i + "个\",\"n\":" + (i + 1) + "}");
                arr.put(new JSONObject().put("id", "call_" + i).put("type", "function").put("function", fn));
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return arr;
    }

    private static AiClient.ToolHandler handler() {
        return new AiClient.ToolHandler() {
            @Override
            public String handle(String name, JSONObject arguments) throws Exception {
                JSONObject r = new JSONObject();
                r.put("tool", name);
                r.put("args", arguments == null ? JSONObject.NULL : arguments.toString());
                r.put("ok", true);
                return r.toString();
            }
        };
    }

    private static AppSettings settings(String model, String maxTokens, String temperature, String topP,
                                        int thinkLevel, boolean enableThinking, boolean deep) {
        AppSettings s = new AppSettings();
        s.chatModel = model;
        s.model = model;
        s.chatBaseUrl = "http://127.0.0.1:18090/v1";
        s.baseUrl = "http://127.0.0.1:18090/v1";
        s.maxTokens = maxTokens;
        s.temperature = temperature;
        s.topP = topP;
        s.thinkLevel = thinkLevel;
        s.enableThinking = enableThinking;
        s.enableDeepThinking = deep;
        return s;
    }

    private static String sha(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
