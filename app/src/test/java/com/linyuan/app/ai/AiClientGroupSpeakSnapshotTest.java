package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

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
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 锁住「群聊成员发言一轮」的行为（{@code AiClient.groupChatSnapshotTest} 里的
 * {@code AiClient.groupChatSpeak}）。
 *
 * <p>做法：测试里用裸 {@link ServerSocket} 起一个本地 HTTP 服务当上游，按场景回不同的 SSE 流，
 * 调 {@code groupChatSpeak} 拿回 {@code GmSpeakResult}，
 * 把结果字段（不含耗时这种每次都变的）加上界面收到的增量拼成一段文本取 SHA-256，
 * 拆完再跑必须得到**同一个哈希**。
 *
 * <p>这个方法拆前拆后都是同一个公开签名，所以这一个测试文件在「拆前 / 拆后」两个状态都能编译。
 *
 * <p>四个场景：
 * <ol>
 *   <li>A：正常一轮，回复里同时有「思考:」和「发言:」；</li>
 *   <li>B：回复里只有「发言:」（没有思考）；</li>
 *   <li>C：一开始就置位停止标记 → 走「轮次用尽」的兜底收尾；</li>
 *   <li>D：允许提问（带 ask_user 工具）→ 上游先回工具调用，再回发言，覆盖工具轮。</li>
 * </ol>
 */
public class AiClientGroupSpeakSnapshotTest {

    /** 拆分前的旧代码跑这四个场景得到的 SHA-256。 */
    private static final String EXPECTED =
            "00277250b91f72514bd217a0afc8799ae0ec84b97cf397d2ad9ae73040145207";

    private ServerSocket server;
    private Thread acceptor;
    private String base;
    /** 每个场景被请求了几次（上游要按次数决定回什么）。 */
    private final Map<String, Integer> hits = new HashMap<>();
    /** 每个场景的请求形态摘要（不含提示词正文——提示词里有当前时间，每次都不一样）。 */
    private final Map<String, String> reqShapes = new HashMap<>();

    @Before public void startServer() throws Exception {
        // 这台机器上可能配了系统代理，JVM 的 HttpURLConnection 会照着走，
        // 本地回环必须绕过代理，否则请求根本到不了测试服务器。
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
        // 头部必须按**字节**读：用 BufferedReader 读会把请求体的头几个字节一起吃掉，
        // 而且正文里的中文是 3 字节，按字符读长度对不上。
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

        JSONObject parsed;
        try {
            parsed = new JSONObject(req);
        } catch (Exception e) {
            parsed = new JSONObject();
        }
        int toolCount = parsed.optJSONArray("tools") == null ? 0 : parsed.optJSONArray("tools").length();
        int msgCount = parsed.optJSONArray("messages") == null ? 0 : parsed.optJSONArray("messages").length();
        reqShapes.put(tag, "model=" + parsed.optString("model")
                + "|stream=" + parsed.optString("stream")
                + "|max_tokens=" + parsed.optString("max_tokens")
                + "|temperature=" + parsed.optString("temperature")
                + "|usage=" + parsed.optString("stream_options")
                + "|tools=" + toolCount
                + "|msgs=" + msgCount);

        StringBuilder payload = new StringBuilder();
        if ("D".equals(tag) && n == 1) {
            // 第一轮：回一个 ask_user 工具调用
            payload.append(chunk("{\"role\":\"assistant\",\"tool_calls\":[{\"index\":0,\"id\":\"call_q1\","
                    + "\"type\":\"function\",\"function\":{\"name\":\"ask_user\","
                    + "\"arguments\":\"{\\\"question\\\":\\\"你更倾向哪个方案？\\\",\\\"options\\\":\\\"甲 / 乙\\\"}\"}}]}"));
            payload.append(chunk("{}"));
            payload.append("data: [DONE]\n\n");
        } else if ("A".equals(tag)) {
            payload.append(chunk("{\"content\":\"思考: 我先看看这条消息。\\n\\n发言: 这是我的发言。\"}"));
            payload.append(chunk("{\"content\":\"尾巴\"}"));
            payload.append(chunk("{}", "stop"));
        } else if ("B".equals(tag)) {
            payload.append(chunk("{\"content\":\"发言: 只有发言没有思考。\"}"));
            payload.append(chunk("{}", "stop"));
        } else {
            payload.append(chunk("{\"content\":\"发言: 工具轮之后补一句。\"}"));
            payload.append(chunk("{}", "stop"));
        }

        byte[] resp = payload.toString().getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        String respHead = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\n"
                + "Content-Length: " + resp.length + "\r\nConnection: close\r\n\r\n";
        out.write(respHead.getBytes(StandardCharsets.UTF_8));
        out.write(resp);
        out.flush();
        s.close();
    }

    private static String chunk(String deltaJson) {
        return chunk(deltaJson, null);
    }

    private static String chunk(String deltaJson, String finish) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"id\":\"t\",\"object\":\"chat.completion.chunk\",\"model\":\"mock\",");
        sb.append("\"choices\":[{\"index\":0,\"delta\":").append(deltaJson);
        if (finish != null) sb.append(",\"finish_reason\":\"").append(finish).append('"');
        sb.append("}]");
        if (finish != null) {
            sb.append(",\"usage\":{\"prompt_tokens\":11,\"completion_tokens\":7,\"total_tokens\":18}");
        }
        sb.append('}');
        return "data: " + sb + "\n\n";
    }

    /** 场景标记写在「当前群聊记录」里，上游靠它决定回什么。 */
    private static String tagOf(String body) {
        if (body.contains("SCEN-D")) return "D";
        if (body.contains("SCEN-B")) return "B";
        if (body.contains("SCEN-A")) return "A";
        return "X";
    }

    // ---------------------------------------------------------------- 场景

    @Test public void groupSpeakIsByteIdenticalToPreSplit() throws Exception {
        String actual = sha256(runAll());
        assertEquals("群聊成员发言行为变了（拆分前后哈希不一致）", EXPECTED, actual);
    }

    private String runAll() throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("===A===\n").append(scenario("A", false, 0));
        sb.append("===B===\n").append(scenario("B", false, 0));
        sb.append("===C===\n").append(scenario("C", true, 0));
        sb.append("===D===\n").append(scenario("D", false, 5000));
        return sb.toString();
    }

    private String scenario(String tag, boolean stop, int goalBudget) throws Exception {
        final StringBuilder deltas = new StringBuilder();
        AiClient.StreamListener listener = new AiClient.StreamListener() {
            @Override public void onReasoningDelta(String delta) {
                deltas.append("R:").append(delta).append('\n');
            }
            @Override public void onContentDelta(String delta) {
                deltas.append("C:").append(delta).append('\n');
            }
            @Override public void onToolStart(String name, String argSummary) {
                deltas.append("TS:").append(name).append(':').append(argSummary).append('\n');
            }
            @Override public void onToolEnd(String name, String resultSummary) {
                deltas.append("TE:").append(name).append(':').append(resultSummary).append('\n');
            }
        };
        AtomicBoolean stopFlag = new AtomicBoolean(stop);
        AiClient.GmSpeakResult r = AiClient.groupChatSpeak(
                base, "sk-test", "mock-model",
                "成员A", "角色描述", "你是一个群聊成员",
                "SCEN-" + tag + "\n【当前群聊记录】\nB: 你好",
                false,               // canSearch
                4096,                // maxOutputTokens
                0,                   // thinkLevel（关掉思考协商，结果才可复现）
                stopFlag,
                null,                // searchToolHandler
                listener,
                goalBudget,          // goalBudgetTokens（>0 才会给 ask_user 工具）
                0,                   // goalUsedTokens
                0,                   // langMode
                AiClient.SpeakLimits.defaults(),
                0,                   // toolMemUsedTok
                0,                   // ownContextTokens
                1,                   // roundNo
                null,                // pullableNames
                false,               // minorityPhase
                0);                  // memStoreUsedTok
        return describe(r) + "---deltas---\n" + deltas + "---req---\n"
                + String.valueOf(reqShapes.get(tag)) + "\n---hits---\n" + hits.get(tag) + "\n";
    }

    private static String describe(AiClient.GmSpeakResult r) {
        StringBuilder sb = new StringBuilder();
        sb.append("speech=").append(r.speech).append('\n');
        sb.append("thought=").append(r.thought).append('\n');
        sb.append("tokens=").append(r.tokens).append('\n');
        sb.append("promptTokens=").append(r.promptTokens).append('\n');
        sb.append("completionTokens=").append(r.completionTokens).append('\n');
        sb.append("contextTokens=").append(r.contextTokens).append('\n');
        sb.append("toolLog=").append(r.toolLog).append('\n');
        sb.append("viaNewSearch=").append(r.viaNewSearch).append('\n');
        sb.append("repeatAborted=").append(r.repeatAborted).append('\n');
        sb.append("repeatSample=").append(r.repeatSample).append('\n');
        sb.append("repeatCount=").append(r.repeatCount).append('\n');
        sb.append("declaredSilent=").append(r.declaredSilent).append('\n');
        sb.append("toolFailCount=").append(r.toolFailCount).append('\n');
        sb.append("finalConfirmed=").append(r.finalConfirmed).append('\n');
        sb.append("question=").append(r.question).append('\n');
        sb.append("questionUrgent=").append(r.questionUrgent).append('\n');
        sb.append("questionMulti=").append(r.questionMulti).append('\n');
        sb.append("questions=").append(r.questions.size()).append('\n');
        for (AiClient.GmQuestion q : r.questions) {
            sb.append("  q|").append(q.text).append('|').append(q.multi).append('\n');
        }
        sb.append("options=").append(r.questionOptions).append('\n');
        sb.append("pulled=").append(r.pulledExperts).append('\n');
        sb.append("pullReasons=").append(r.pulledReasons).append('\n');
        sb.append("feedback=").append(r.feedback.size()).append('\n');
        for (AiClient.GmFeedbackItem f : r.feedback) {
            sb.append("  f|").append(f.category).append('|').append(f.title).append('\n');
        }
        return sb.toString();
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
