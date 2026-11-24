package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 锁住「流式响应里一个 chunk 的解析」行为（{@code AiClient.parseStreamChunk}）。
 *
 * <p>做法：先在**拆分前**的旧代码里插临时探针 {@code __probe136}，把「解析一个 chunk」那段
 * 原句原样跑一遍，12 个 chunk 跑完把状态（正文 / 思考 / finish_reason / 各类计数 /
 * 合并后的 tool_calls / 回调给界面的增量）拼成一段文本取 SHA-256；拆完再跑新方法，
 * 同样一批 chunk 必须得到**同一个哈希**。
 *
 * <p>探针与新方法都用反射调用，所以这一个文件在「拆前 / 拆后」两个状态都能编译。
 */
public class AiClientStreamChunkSnapshotTest {

    /** 拆分前的旧代码（探针 {@code __probe136}）跑同一批 chunk 得到的 SHA-256。 */
    private static final String EXPECTED =
            "0532f95c422c3201dd03caede7b33b78f539ce6a3a6bb9486d669146b8e8fa3e";

    /** 拆完后：新方法跑同一批 chunk，哈希必须和拆分前逐字节相同。 */
    @Test public void chunkParsingIsByteIdenticalToPreSplit() throws Exception {
        String actual = sha256(runSplit());
        assertEquals("流式 chunk 解析行为变了（拆分前后哈希不一致）", EXPECTED, actual);
    }

    // ---------------------------------------------------------------- 拆分后的路径

    private static String runSplit() throws Exception {
        Class<?> stClass = Class.forName("com.linyuan.app.ai.AiClient$StreamState");
        Object st = stClass.getDeclaredConstructor().newInstance();
        ToolCallAssembler tools = new ToolCallAssembler();
        StringBuilder deltas = new StringBuilder();
        Method parse = Class.forName("com.linyuan.app.ai.AiStreamIo").getDeclaredMethod("parseStreamChunk",
                JSONObject.class, stClass, ToolCallAssembler.class, AiClient.StreamListener.class);
        parse.setAccessible(true);

        JSONArray chunks = chunks();
        for (int i = 0; i < chunks.length(); i++) {
            parse.invoke(null, chunks.getJSONObject(i), st, tools, listener(deltas));
        }

        StringBuilder contentBuf = (StringBuilder) field(stClass, st, "contentBuf");
        StringBuilder reasoningBuf = (StringBuilder) field(stClass, st, "reasoningBuf");
        String[] finishReason = (String[]) field(stClass, st, "finishReason");
        boolean[] sawFinish = (boolean[]) field(stClass, st, "sawFinish");
        int[] cdCount = (int[]) field(stClass, st, "cdCount");
        int[] cdMaxLen = (int[]) field(stClass, st, "cdMaxLen");
        int[] rdCount = (int[]) field(stClass, st, "rdCount");

        return contentBuf + "\n" + reasoningBuf + "\n" + finishReason[0] + "\n"
                + sawFinish[0] + "\n" + cdCount[0] + "\n" + cdMaxLen[0] + "\n"
                + rdCount[0] + "\n" + tools.toAssistantMessage("").toString() + "\n"
                + deltas.toString();
    }

    private static Object field(Class<?> cls, Object obj, String name) throws Exception {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(obj);
    }

    // ---------------------------------------------------------------- 共用：chunk 样本

    private static AiClient.StreamListener listener(final StringBuilder deltas) {
        return new AiClient.StreamListener() {
            @Override public void onReasoningDelta(String delta) {
                deltas.append("R:").append(delta).append('\n');
            }
            @Override public void onContentDelta(String delta) {
                deltas.append("C:").append(delta).append('\n');
            }
            @Override public void onToolStart(String name, String argSummary) { }
            @Override public void onToolEnd(String name, String resultSummary) { }
        };
    }

    /**
     * 12 个 chunk，覆盖：usage、正常正文、续写标记、reasoning_content、reasoning、
     * 空 choices、没有 delta、空正文、finish_reason=null、null 正文、
     * tool_calls 分片、工具参数第二片、结束块。
     */
    private static JSONArray chunks() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("usage", new JSONObject()
                .put("prompt_tokens", 11).put("completion_tokens", 7).put("total_tokens", 18)));
        arr.put(delta(new JSONObject().put("content", "你好")));
        arr.put(delta(new JSONObject().put("content", "尾巴<END")));
        arr.put(delta(new JSONObject().put("reasoning_content", "先想一下")));
        arr.put(delta(new JSONObject().put("reasoning", "再想")));
        arr.put(new JSONObject().put("choices", new JSONArray()));
        arr.put(new JSONObject().put("choices", new JSONArray().put(new JSONObject().put("index", 0))));
        arr.put(withFinish(new JSONObject().put("content", ""), "stop"));
        arr.put(withFinish(new JSONObject().put("content", JSONObject.NULL), "null"));
        arr.put(delta(new JSONObject().put("tool_calls", new JSONArray().put(new JSONObject()
                .put("index", 0).put("id", "call_a").put("type", "function")
                .put("function", new JSONObject().put("name", "web_search")
                        .put("arguments", "{\"q\":"))))));
        arr.put(delta(new JSONObject().put("tool_calls", new JSONArray().put(new JSONObject()
                .put("index", 0)
                .put("function", new JSONObject().put("arguments", "\"林渊\"}"))))));
        arr.put(withFinish(new JSONObject().put("content", "!"), null));
        assertTrue(arr.length() == 12);
        return arr;
    }

    private static JSONObject delta(JSONObject d) throws Exception {
        return new JSONObject().put("choices", new JSONArray().put(
                new JSONObject().put("index", 0).put("delta", d)));
    }

    private static JSONObject withFinish(JSONObject d, String finish) throws Exception {
        JSONObject choice = new JSONObject().put("index", 0).put("delta", d);
        if (finish != null) {
            choice.put("finish_reason", finish);
        }
        return new JSONObject().put("choices", new JSONArray().put(choice));
    }

    private static String sha256(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) {
            sb.append(Character.forDigit((b >> 4) & 0xf, 16));
            sb.append(Character.forDigit(b & 0xf, 16));
        }
        return sb.toString();
    }
}
