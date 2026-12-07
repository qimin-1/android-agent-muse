package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * 锁住主助手「流式 + 工具」这条链路里被拆出去的那几段纯逻辑：
 * 历史与多模态消息装配、请求体装配、续写回灌、纠正回灌、最终答复清洗。
 *
 * 期望哈希是在**拆分前的旧代码**上算出来的 —— 那时这几段还写在
 * chatWithToolsStream 里，拆完之后同样输入必须得到一字不差的结果。
 */
public class AiClientChatStreamSnapshotTest {

    private static final String EXPECTED =
            "2fbb42b9adbb3570c4d8e21c12cfe0791f6a985e79622939091e2d59cab5afac";

    @Test
    public void chatStreamPartsAreStable() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Object[] s : scenarios()) {
            sb.append(runScenario(s));
            sb.append('\n');
        }
        String hash = sha(sb.toString());
        assertEquals(EXPECTED, hash);
    }

    /** 一组场景的输出：请求消息、请求体、续写回灌、纠正回灌、最终答复清洗。 */
    private static String runScenario(Object[] s) throws Exception {
        String systemPrompt = (String) s[0];
        List<AppDatabase.MessageItem> history = (List<AppDatabase.MessageItem>) s[1];
        String userText = (String) s[2];
        String imageBase64Png = (String) s[3];
        AppSettings settings = (AppSettings) s[4];
        JSONArray tools = (JSONArray) s[5];
        boolean sendTools = (Boolean) s[6];
        String content = (String) s[7];
        String toolLog = (String) s[8];
        ReplyNudge.Kind nudge = (ReplyNudge.Kind) s[9];
        StringBuilder contentAll = (StringBuilder) s[10];

        StringBuilder sb = new StringBuilder();

        JSONArray messages = (JSONArray) call("buildChatMessages",
                new Class<?>[]{String.class, List.class, String.class, String.class},
                new Object[]{systemPrompt, history, userText, imageBase64Png});
        sb.append(messages.toString()).append('\n');

        JSONObject body = (JSONObject) call("buildChatStreamBody",
                new Class<?>[]{AppSettings.class, JSONArray.class, JSONArray.class, boolean.class},
                new Object[]{settings, messages, tools, sendTools});
        sb.append(body.toString()).append('\n');

        call("addContinueMessages", new Class<?>[]{JSONArray.class, String.class},
                new Object[]{messages, content});
        sb.append(messages.toString()).append('\n');

        call("addNudgeMessages", new Class<?>[]{JSONArray.class, ReplyNudge.Kind.class, String.class},
                new Object[]{messages, nudge, content});
        sb.append(messages.toString()).append('\n');

        String full = (String) call("sanitizeFullContent",
                new Class<?>[]{StringBuilder.class, String.class, String.class},
                new Object[]{contentAll, content, toolLog});
        sb.append(full).append('\n');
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

    private static List<Object[]> scenarios() {
        List<Object[]> out = new ArrayList<>();

        AppSettings s1 = settings("deepseek-v4-flash", "110000", "0.6", "1.0");
        out.add(new Object[]{"你是lin渊。", null, "你好", null, s1, null, false,
                "这是普通回答。", "", ReplyNudge.Kind.FABRICATED, new StringBuilder()});

        List<AppDatabase.MessageItem> hist = new ArrayList<>();
        hist.add(new AppDatabase.MessageItem(1L, "user", "之前问过什么", null, 0L));
        hist.add(new AppDatabase.MessageItem(2L, "assistant", "之前的回答", null, 0L));
        AppSettings s2 = settings("gpt-x", "4096", "0.35", "0.9");
        JSONArray tools = new JSONArray();
        try {
            tools.put(new JSONObject().put("type", "function")
                    .put("function", new JSONObject().put("name", "web_search")));
        } catch (Exception ignored) { }
        out.add(new Object[]{"系统提示二", hist, "看这张图", "QUJD", s2, tools, true,
                "被截断的一段话", "有工具日志", ReplyNudge.Kind.ANNOUNCEMENT, new StringBuilder("之前的内容")});

        AppSettings s3 = settings("m3", "", "", "");
        out.add(new Object[]{"系统提示三", null, "第三个", null, s3, new JSONArray(), true,
                "正常内容\n〔我当时查到的资料〕\n更多内容", "", ReplyNudge.Kind.CLAIMED_SEND,
                new StringBuilder()});

        AppSettings s4 = settings("m4", "1000", "0.1", "0.2");
        out.add(new Object[]{"系统提示四", hist, "第四个", null, s4, tools, true,
                "我已经发出去了", "type", ReplyNudge.Kind.NONE, new StringBuilder("前缀内容")});

        AppSettings s5 = settings("m5", "2000", "0.5", "1.0");
        out.add(new Object[]{"", null, "", "  ", s5, null, false,
                "", null, ReplyNudge.Kind.FABRICATED, new StringBuilder("前缀")});

        return out;
    }

    private static AppSettings settings(String model, String maxTokens, String temperature, String topP) {
        AppSettings s = new AppSettings();
        s.chatModel = model;
        s.maxTokens = maxTokens;
        s.temperature = temperature;
        s.topP = topP;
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
