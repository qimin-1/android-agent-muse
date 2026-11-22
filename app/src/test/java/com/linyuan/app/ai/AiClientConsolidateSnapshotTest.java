package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 锁住「记忆整理一轮」({@code MemoryConsolidation.consolidateMemories}) 的行为。
 *
 * <p>做法和 {@link AiClientChatSnapshotTest} 一样：测试里用裸 {@link ServerSocket} 当上游，
 * 按场景回不同的响应；把「结果的每个字段（ok / error / 每条 op / 每个实体）+ 请求形态」
 * 拼成文本取 SHA-256。拆分前后必须得到同一个哈希。
 *
 * <p>十个场景：
 * <ol>
 *   <li>A：200，ops（add + update）+ entities；</li>
 *   <li>B：200，JSON 里没有 ops；</li>
 *   <li>C：200，正文不是 JSON；</li>
 *   <li>D：400；</li>
 *   <li>E：200，没有 choices；</li>
 *   <li>F：200，choices[0] 没有 message；</li>
 *   <li>G：settings 为 null → 不发请求；</li>
 *   <li>H：Key 为空 → 不发请求；</li>
 *   <li>I：记忆模型留空 → 回落主对话模型；</li>
 *   <li>J：单独配了记忆 baseUrl → 请求路径走它。</li>
 * </ol>
 */
public class AiClientConsolidateSnapshotTest {

    /** 拆分前的旧代码跑这十个场景得到的 SHA-256。 */
    private static final String EXPECTED =
            "11799e9de2d695a17843cf8c6e73d5ddb6426f515a276c3df9ec37ad92ae1410";

    private ServerSocket server;
    private Thread acceptor;
    private String base;
    private final Map<String, Integer> hits = new HashMap<>();
    private final Map<String, String> reqShapes = new HashMap<>();

    @Before public void startServer() throws Exception {
        System.setProperty("http.nonProxyHosts", "127.0.0.1|localhost");
        System.setProperty("https.nonProxyHosts", "127.0.0.1|localhost");
        server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        base = "http://127.0.0.1:" + server.getLocalPort() + "/v1";
        acceptor = new Thread(new Runnable() {
            @Override public void run() {
                while (!server.isClosed()) {
                    try {
                        final Socket s = server.accept();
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
        ByteArrayOutputStream headBuf = new ByteArrayOutputStream();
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
        String path = "";
        String[] headLines = headText.split("\r\n");
        if (headLines.length > 0) {
            String[] parts = headLines[0].split(" ");
            if (parts.length > 1) path = parts[1];
        }
        int contentLength = 0;
        for (String hl : headLines) {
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
        hits.merge(tag, 1, Integer::sum);
        reqShapes.put(tag, shapeOf(path, req));

        int code = 200;
        String payload;
        switch (tag) {
            case "A":
                payload = completion("{\"ops\":[{"
                        + "\"op\":\"add\",\"store\":\"memory\",\"category\":\"偏好\",\"content\":\"用户爱喝美式\"},"
                        + "{\"op\":\"update\",\"id\":12,\"content\":\"用户改喝拿铁\"}],"
                        + "\"entities\":[{\"name\":\"lin渊\",\"type\":\"项目\",\"attributes\":\"安卓\"}]}");
                break;
            case "B":
                payload = completion("{\"done\":true}");
                break;
            case "C":
                payload = completion("抱歉，我不能这么做");
                break;
            case "D":
                code = 400;
                payload = "{\"error\":\"bad request\"}";
                break;
            case "E":
                payload = "{\"object\":\"chat.completion\"}";
                break;
            case "F":
                payload = "{\"choices\":[{\"index\":0}]}";
                break;
            case "I":
                payload = completion("{\"ops\":[]}");
                break;
            case "J":
                payload = completion("{\"ops\":[]}");
                break;
            default:
                payload = completion("{}");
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
    }

    private static String completion(String content) {
        return "{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":"
                + JSONObject.quote(content) + "}}]}";
    }

    /** 场景标记写在待整理的对话原文里。 */
    private static String tagOf(String body) {
        for (String t : new String[]{"J", "I", "H", "G", "F", "E", "D", "C", "B", "A"}) {
            if (body.contains("CONS-" + t)) return t;
        }
        return "X";
    }

    /** 只记结构：路径、模型、采样、消息角色、用户提示词哈希（提示词本身是纯拼装）。 */
    private static String shapeOf(String path, String req) throws Exception {
        JSONObject o;
        try {
            o = new JSONObject(req);
        } catch (Exception e) {
            return "unparsable|path=" + path;
        }
        JSONArray msgs = o.optJSONArray("messages");
        StringBuilder roles = new StringBuilder();
        String userPrompt = "";
        if (msgs != null) {
            for (int i = 0; i < msgs.length(); i++) {
                JSONObject m = msgs.optJSONObject(i);
                if (m == null) continue;
                if (i > 0) roles.append(',');
                roles.append(m.optString("role"));
                if (m.optString("role").equals("user")) userPrompt = m.optString("content");
            }
        }
        List<String> keys = new ArrayList<>();
        Iterator<String> it = o.keys();
        while (it.hasNext()) keys.add(it.next());
        Collections.sort(keys);
        return "path=" + path
                + "|model=" + o.optString("model")
                + "|stream=" + o.optString("stream", "<absent>")
                + "|max_tokens=" + o.optString("max_tokens")
                + "|temperature=" + o.optString("temperature")
                + "|roles=" + roles
                + "|keys=" + keys
                + "|prompt=" + sha256(userPrompt);
    }

    // ---------------------------------------------------------------- 场景

    @Test public void consolidateIsByteIdenticalToPreSplit() throws Exception {
        String first = sha256(runAll());
        String second = sha256(runAll());
        assertEquals("同一份代码跑两次结果就不一样（有随时间变化的字段混进了哈希）", first, second);
        assertEquals("记忆整理一轮的行为变了（拆分前后哈希不一致）", EXPECTED, first);
        for (String t : new String[]{"A", "B", "C", "D", "E", "F", "I", "J"}) {
            assertEquals("场景 " + t + " 没有真的打到上游", Integer.valueOf(1), hits.get(t));
        }
        assertEquals("G/H 不该发请求", null, hits.get("G"));
        assertEquals("G/H 不该发请求", null, hits.get("H"));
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
        s.memoryThinkLevel = 0;
        if ("H".equals(tag)) {
            s.chatApiKey = "  ";
            s.apiKey = "  ";
        }
        if ("I".equals(tag)) {
            s.chatModel = "main-model";
            s.model = "main-model";
            s.memoryModel = "   ";
        }
        if ("J".equals(tag)) {
            s.memoryBaseUrl = base.replace("/v1", "") + "/mem";
        }

        List<String> existing = new ArrayList<>();
        existing.add("101 | 偏好 | 用户爱喝美式");
        existing.add("102 | 目标 | 用户在重构安卓项目");

        StringBuilder out = new StringBuilder();
        try {
            MemoryConsolidation.ConsolidateResult r = "G".equals(tag)
                    ? MemoryConsolidation.consolidateMemories(null, existing, "CONS-G 一段对话")
                    : MemoryConsolidation.consolidateMemories(s, existing, "CONS-" + tag + " 用户：今天想改喝拿铁");
            out.append("ok=").append(r.ok).append("|error=").append(r.error).append("|ops=");
            for (MemoryOpsParser.MemoryOp op : r.ops) {
                out.append('[').append(op.op).append('|').append(op.id).append('|').append(op.store)
                        .append('|').append(op.category).append('|').append(op.content).append(']');
            }
            out.append("|entities=");
            for (MemoryOpsParser.EntityOp e : r.entities) {
                out.append('[').append(e.name).append('|').append(e.type).append('|')
                        .append(e.attributes).append(']');
            }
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
