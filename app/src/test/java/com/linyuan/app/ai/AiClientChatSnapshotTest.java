package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 锁住「主对话非流式一轮」({@code AiClient.chat}) 的行为。
 *
 * <p>做法：测试里用裸 {@link ServerSocket} 起一个本地 HTTP 服务当上游，按场景回不同的
 * 非流式 JSON / 错误码，调 {@code chat} 拿回 {@code ChatResult}，
 * 把结果（正文 / 思考，或异常类型与消息）加上请求形态拼成一段文本取 SHA-256。
 * 拆分前后必须得到**同一个哈希**。
 *
 * <p>{@code chat} 拆前拆后都是同一个公开签名，所以这个测试文件在「拆前 / 拆后」两个状态都能编译。
 *
 * <p>十个场景：
 * <ol>
 *   <li>A：{@code mode="mock"} → 根本不发请求；</li>
 *   <li>B：200，正文 + {@code reasoning_content}；</li>
 *   <li>C：200，正文 + 只有 {@code reasoning} 字段；</li>
 *   <li>D：200，正文为空 → 抛异常；</li>
 *   <li>E：400 → 抛异常；</li>
 *   <li>F：200，没有 choices → 抛异常；</li>
 *   <li>G：200，choices[0] 没有 message → 抛异常；</li>
 *   <li>H：记忆开启 + 三条记忆 + 常驻指示 + 两条历史；</li>
 *   <li>I：记忆关闭（同样的记忆与常驻指示都不该进提示词）；</li>
 *   <li>J：带图（多模态消息）。</li>
 * </ol>
 */
public class AiClientChatSnapshotTest {

    /** 拆分前的旧代码跑这十个场景得到的 SHA-256。 */
    private static final String EXPECTED =
            "7171132e4636353a39212f2233463b8f0602554b1f9843cb77b1b947c923b8f0";

    private ServerSocket server;
    private Thread acceptor;
    private String base;
    /** 每个场景被请求了几次。 */
    private final Map<String, Integer> hits = new HashMap<>();
    /** 每个场景的请求形态摘要（只记结构，不记含当前时间的提示词正文）。 */
    private final Map<String, String> reqShapes = new HashMap<>();

    @Before public void startServer() throws Exception {
        // 这台机器可能配了系统代理，本地回环必须绕过，否则请求到不了测试服务器。
        System.setProperty("http.nonProxyHosts", "127.0.0.1|localhost");
        System.setProperty("https.nonProxyHosts", "127.0.0.1|localhost");
        server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        base = "http://127.0.0.1:" + server.getLocalPort() + "/v1";
        acceptor = new Thread(new Runnable() {
            @Override public void run() {
                while (!server.isClosed()) {
                    try {
                        Socket s = server.accept();
                        Thread t = new Thread(new Runnable() {
                            @Override public void run() {
                                try { serve(s); } catch (Exception ignored) { }
                            }
                        });
                        t.setDaemon(true);
                        t.start();
                    } catch (Exception e) {
                        if (server.isClosed()) return;
                    }
                }
            }
        });
        acceptor.setDaemon(true);
        acceptor.start();
    }

    @After public void stopServer() {
        try {
            if (server != null) server.close();
        } catch (Exception ignored) { }
    }

    // ---------------------------------------------------------------- 上游

    private void serve(Socket s) throws Exception {
        InputStream in = s.getInputStream();
        java.io.ByteArrayOutputStream headBuf = new java.io.ByteArrayOutputStream();
        while (true) {
            int b = in.read();
            if (b < 0) break;
            headBuf.write(b);
            byte[] arr = headBuf.toByteArray();
            int n = arr.length;
            if (n >= 4 && arr[n - 4] == '\r' && arr[n - 3] == '\n'
                    && arr[n - 2] == '\r' && arr[n - 1] == '\n') break;
        }
        String headText = new String(headBuf.toByteArray(), StandardCharsets.UTF_8);
        int contentLength = 0;
        for (String hl : headText.split("\r\n")) {
            String low = hl.toLowerCase();
            if (low.startsWith("content-length:")) {
                contentLength = Integer.parseInt(hl.substring(hl.indexOf(':') + 1).trim());
            }
        }
        byte[] body = new byte[contentLength];
        int read = 0;
        while (read < contentLength) {
            int n = in.read(body, read, contentLength - read);
            if (n < 0) break;
            read += n;
        }
        String req = new String(body, 0, Math.max(0, read), StandardCharsets.UTF_8);
        String tag = tagOf(req);
        int n = hits.merge(tag, 1, Integer::sum);
        reqShapes.put(tag, shapeOf(req));

        int code = 200;
        String payload;
        switch (tag) {
            case "B":
                payload = completion("正文-B", "思考-B");
                break;
            case "C":
                payload = "{\"choices\":[{\"message\":{\"content\":\"正文-C\",\"reasoning\":\"思考-C\"}}]}";
                break;
            case "D":
                payload = completion("   ", null);
                break;
            case "E":
                code = 400;
                payload = "{\"error\":\"tools not supported\"}";
                break;
            case "F":
                payload = "{\"object\":\"chat.completion\"}";
                break;
            case "G":
                payload = "{\"choices\":[{\"index\":0}]}";
                break;
            case "H":
                payload = completion("正文-H", null);
                break;
            case "I":
                payload = completion("正文-I", null);
                break;
            case "J":
                payload = completion("正文-J", null);
                break;
            default:
                payload = completion("正文-X", null);
                break;
        }
        byte[] resp = payload.getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        String reason = code == 200 ? "OK" : "Bad Request";
        String respHead = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: application/json\r\n"
                + "Content-Length: " + resp.length + "\r\nConnection: close\r\n\r\n";
        out.write(respHead.getBytes(StandardCharsets.UTF_8));
        out.write(resp);
        out.flush();
        s.close();
        if (n < 0) throw new IllegalStateException();
    }

    private static String completion(String content, String reasoning) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"")
                .append(content).append('"');
        if (reasoning != null) {
            sb.append(",\"reasoning_content\":\"").append(reasoning).append('"');
        }
        sb.append("}}]}");
        return sb.toString();
    }

    /** 场景标记写在用户消息里，上游靠它决定回什么。 */
    private static String tagOf(String body) {
        for (String t : new String[]{"J", "I", "H", "G", "F", "E", "D", "C", "B", "A"}) {
            if (body.contains("SCEN-" + t)) return t;
        }
        return "X";
    }

    /**
     * 只记录请求的**结构**：模型、采样参数、消息角色序列、系统提示词里有没有记忆段 /
     * 常驻指示 / 默认人格，最后一条用户消息是不是多模态。提示词里带当前时间，
     * 所以正文一个字都不能进哈希。
     */
    private static String shapeOf(String req) {
        JSONObject o;
        try {
            o = new JSONObject(req);
        } catch (Exception e) {
            return "unparsable";
        }
        JSONArray msgs = o.optJSONArray("messages");
        StringBuilder roles = new StringBuilder();
        String sys = "";
        boolean lastIsParts = false;
        int memLines = 0;
        if (msgs != null) {
            for (int i = 0; i < msgs.length(); i++) {
                JSONObject m = msgs.optJSONObject(i);
                if (m == null) continue;
                if (i > 0) roles.append(',');
                roles.append(m.optString("role"));
                Object c = m.opt("content");
                if (i == 0 && c instanceof String) sys = (String) c;
                if (c instanceof JSONArray) lastIsParts = true;
            }
        }
        int at = sys.indexOf("Long-term memories on file:");
        if (at >= 0) {
            for (String line : sys.substring(at).split("\n")) {
                if (line.startsWith("- ")) memLines++;
            }
        }
        return "model=" + o.optString("model")
                + "|stream=" + o.optString("stream", "<absent>")
                + "|max_tokens=" + o.optString("max_tokens")
                + "|temperature=" + o.optString("temperature")
                + "|top_p=" + o.optString("top_p")
                + "|freq=" + o.optString("frequency_penalty")
                + "|pres=" + o.optString("presence_penalty")
                + "|roles=" + roles
                + "|sys_mem=" + sys.contains("Long-term memories on file:")
                + "|sys_memLines=" + memLines
                + "|sys_pinned=" + sys.contains("[User's standing instructions]")
                + "|sys_default=" + sys.contains("你是lin渊。回答要短、口语化")
                + "|sys_custom=" + sys.contains("SCEN-")
                + "|last_parts=" + lastIsParts
                + "|keys=" + keysOf(o);
    }

    private static String keysOf(JSONObject o) {
        List<String> keys = new ArrayList<>();
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) keys.add(it.next());
        java.util.Collections.sort(keys);
        return keys.toString();
    }

    // ---------------------------------------------------------------- 场景

    @Test public void chatIsByteIdenticalToPreSplit() throws Exception {
        String first = sha256(runAll());
        String second = sha256(runAll());
        assertEquals("同一份代码跑两次结果就不一样（有随时间变化的字段混进了哈希）", first, second);
        assertEquals("主对话非流式一轮的行为变了（拆分前后哈希不一致）", EXPECTED, first);
    }

    private String runAll() throws Exception {
        hits.clear();
        reqShapes.clear();
        StringBuilder sb = new StringBuilder();
        for (String tag : new String[]{"A", "B", "C", "D", "E", "F", "G", "H", "I", "J"}) {
            sb.append("===").append(tag).append("===\n").append(scenario(tag));
        }
        return sb.toString();
    }

    private String scenario(String tag) {
        AppSettings s = new AppSettings();
        s.chatModel = "mock-model";
        s.model = "mock-model";
        s.chatBaseUrl = base;
        s.baseUrl = base;
        s.chatApiKey = "sk-test";
        s.apiKey = "sk-test";
        s.maxTokens = "4096";
        s.temperature = "0.6";
        s.topP = "1.0";
        s.frequencyPenalty = 0.1;
        s.presencePenalty = 0.2;
        s.thinkLevel = 0;
        s.enableThinking = false;
        s.systemPrompt = "SCEN-" + tag + " 自定义提示词";
        s.memoryEnabled = true;
        s.memoryPinnedNotes = "常驻指示：回答短一点";
        if ("A".equals(tag)) {
            s.mode = "mock";
        }
        if ("I".equals(tag)) {
            s.memoryEnabled = false;
        }
        List<String> memories = new ArrayList<>();
        memories.add("用户喜欢喝美式");
        memories.add("   ");
        memories.add("用户在做一个安卓项目");
        List<AppDatabase.MessageItem> history = new ArrayList<>();
        history.add(new AppDatabase.MessageItem(1L, "user", "之前问过什么", null, 0L));
        history.add(new AppDatabase.MessageItem(2L, "assistant", "之前的回答\n@@TOOLS:x", null, 0L));

        String image = "J".equals(tag) ? "AABBCC" : null;
        StringBuilder out = new StringBuilder();
        try {
            AiClient.ChatResult r = AiClient.chat(s, "SCEN-" + tag + " 用户这句话", memories, history, image);
            out.append("ok|content=").append(r.content)
                    .append("|reasoning=").append(r.reasoning)
                    .append("|tokens=").append(r.totalTokens)
                    .append("|context=").append(r.contextTokens)
                    .append("|toolLog=").append(r.toolLog);
        } catch (Throwable t) {
            out.append("err|").append(t.getClass().getName()).append('|').append(t.getMessage());
        }
        out.append("\n---req---\n").append(String.valueOf(reqShapes.get(tag)))
                .append("\n---hits---\n").append(hits.get(tag)).append('\n');
        return out.toString();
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
