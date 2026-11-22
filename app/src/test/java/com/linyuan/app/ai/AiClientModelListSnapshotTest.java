package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 锁住「拉取模型列表」({@code AiClient.fetchModelList}) 的行为。
 *
 * <p>做法：测试里用裸 {@link ServerSocket} 起一个本地 HTTP 服务当上游，按场景回不同的
 * JSON / 错误码 / 非 JSON 页面，���新���旧两套实现各跑一遍：
 * 返回的模型列表、抛出的异常类型与消息、连同上游收到的请求头，拼成一段文本比对。
 * 拆分前后必须**完全一致**。
 *
 * <p>旧实现是拆分前的代码逐字抠出来改名的（见文件末尾 {@code old*} 那一段），
 * 所以这个测试在「拆前 / 拆后」两个状态都能编译。
 *
 * <p>场景：
 * <ol>
 *   <li>A：{@code data} 数组，返回的 id 排序后返回；</li>
 *   <li>B：只有 {@code models} 数组（没有 {@code data}）；</li>
 *   <li>C：地址以 {@code /v1} 结尾，只有��个候选端点；</li>
 *   <li>D：地址不带 {@code /v1}，第一个候选 404、第二个成功（回退链路）；</li>
 *   <li>E：401 → 鉴权提示；</li>
 *   <li>F：403 → 鉴权提示；</li>
 *   <li>G：200 但返回的是网页（不是 JSON）；</li>
 *   <li>H：200 且模型列表为空；</li>
 *   <li>I：500；</li>
 *   <li>J：混合条目（id / name / 纯字符串 / null / 空白 id）；</li>
 *   <li>K：地址尾部多个斜杠；</li>
 *   <li>L：地址以 {@code /chat/completions} 结尾，三个候选端点；</li>
 *   <li>M：地址为空；</li>
 *   <li>N：所有候选都 404；</li>
 *   <li>O：连不上（端口没人监听）。</li>
 * </ol>
 */
public class AiClientModelListSnapshotTest {

    /** 拆分前的旧实现跑完这十五个场景得到的 SHA-256。 */
    private static final String EXPECTED = "7b82b4033a6b3ef99a1afa3cef6fa790d624eb1faf5c549f3152e37e92dfbd5a";

    private ServerSocket server;
    private Thread acceptor;
    private String root;
    /** 每个场景里上游收到的请求头摘要。 */
    private final Map<String, String> reqHeaders = new HashMap<>();

    @Before public void startServer() throws Exception {
        // 这台机器可能配了系统代理，本地回环必须绕过，否则请求到不了测试服务器。
        System.setProperty("http.nonProxyHosts", "127.0.0.1|localhost");
        System.setProperty("https.nonProxyHosts", "127.0.0.1|localhost");
        server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        root = "http://127.0.0.1:" + server.getLocalPort();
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
        String requestLine = headText.split("\r\n")[0];
        String[] parts = requestLine.split(" ");
        String path = parts.length > 1 ? parts[1] : "/";
        String tag = tagOf(path);

        StringBuilder hdr = new StringBuilder();
        for (String hl : headText.split("\r\n")) {
            String low = hl.toLowerCase();
            if (low.startsWith("accept:") || low.startsWith("authorization:")) {
                hdr.append(hl.trim()).append(';');
            }
        }
        reqHeaders.put(tag, hdr.toString());

        int code = 200;
        String payload;
        switch (tag) {
            case "A":
                payload = "{\"data\":[{\"id\":\"b-model\"},{\"id\":\"a-model\"}]}";
                break;
            case "B":
                payload = "{\"models\":[{\"name\":\"n2\"},{\"name\":\"n1\"}]}";
                break;
            case "C":
                payload = "{\"data\":[{\"id\":\"c-model\"}]}";
                break;
            case "D":
                if (path.contains("/v1/models")) {
                    code = 404;
                    payload = "{\"error\":\"no such endpoint\"}";
                } else {
                    payload = "{\"data\":[{\"id\":\"d-model\"}]}";
                }
                break;
            case "E":
                code = 401;
                payload = "{\"error\":\"invalid api key\"}";
                break;
            case "F":
                code = 403;
                payload = "{\"error\":\"forbidden\"}";
                break;
            case "G":
                payload = "<html><body>login page</body></html>";
                break;
            case "H":
                payload = "{\"data\":[]}";
                break;
            case "I":
                code = 500;
                payload = "boom";
                break;
            case "J":
                payload = "{\"data\":[{\"id\":\"  j1  \"},{\"name\":\"j2\"},null,\"j3\",{\"id\":\"\"},{\"id\":\"   \"}]}";
                break;
            case "K":
                payload = "{\"data\":[{\"id\":\"k-model\"}]}";
                break;
            case "L":
                payload = "{\"data\":[{\"id\":\"l-model\"}]}";
                break;
            case "N":
                code = 404;
                payload = "{\"error\":\"nope\"}";
                break;
            default:
                payload = "{\"data\":[{\"id\":\"x-model\"}]}";
                break;
        }
        byte[] resp = payload.getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        String reason = code == 200 ? "OK" : "Error";
        String respHead = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: application/json\r\n"
                + "Content-Length: " + resp.length + "\r\nConnection: close\r\n\r\n";
        out.write(respHead.getBytes(StandardCharsets.UTF_8));
        out.write(resp);
        out.flush();
        s.close();
    }

    /** 场景标记放在路径第一段里。 */
    private static String tagOf(String path) {
        String p = path.startsWith("/") ? path.substring(1) : path;
        int slash = p.indexOf('/');
        String tag = slash < 0 ? p : p.substring(0, slash);
        return tag.isEmpty() ? "X" : tag;
    }

    // ---------------------------------------------------------------- 场景

    @Test public void newImplementationMatchesPreSplitOnEveryScenario() throws Exception {
        String newText = canonical(false);
        String oldText = canonical(true);
        assertEquals("拆分前后行为不一致：\n--- 旧 ---\n" + oldText + "\n--- 新 ---\n" + newText,
                oldText, newText);
    }

    @Test public void canonicalResultIsStable() throws Exception {
        assertEquals("同一份代码跑两次结果就不一样", canonical(true), canonical(true));
        assertEquals("拉取模型列表的行为变了（拆分前后哈希不一致）", EXPECTED, sha256(canonical(true)));
    }

    @Test public void oldAndNewAgreeOnEverySingleScenario() throws Exception {
        for (String tag : TAGS) {
            String oldOut = runScenario(tag, true);
            String newOut = runScenario(tag, false);
            assertEquals("场景 " + tag + " 拆分前后不一致：\n旧: " + oldOut + "\n新: " + newOut,
                    oldOut, newOut);
        }
    }

    private static final String[] TAGS = {
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O",
    };

    /** 依次跑完所有场景，把结果拼成一段可哈希的文本。 */
    private String canonical(boolean useOld) throws Exception {
        reqHeaders.clear();
        StringBuilder sb = new StringBuilder();
        for (String tag : TAGS) {
            sb.append("===").append(tag).append("===\n").append(runScenario(tag, useOld));
        }
        // 端口每次随机，抹掉再哈希，才能跨运行稳定。
        return sb.toString().replace(root, "<root>");
    }

    private String runScenario(String tag, boolean useOld) {
        String base;
        String apiKey = "sk-test";
        switch (tag) {
            case "C":
                base = root + "/C/v1";
                break;
            case "K":
                base = root + "/K///";
                break;
            case "L":
                base = root + "/L/v1/chat/completions";
                break;
            case "M":
                base = "   ";
                break;
            case "O":
                base = "http://127.0.0.1:1/v1";
                break;
            default:
                base = root + "/" + tag;
                break;
        }
        StringBuilder out = new StringBuilder();
        out.append("base=").append(base).append('\n');
        try {
            List<String> models = useOld
                    ? oldFetchModelList(base, apiKey)
                    : AiClient.fetchModelList(base, apiKey);
            out.append("ok|").append(models);
        } catch (Throwable t) {
            out.append("err|").append(t.getClass().getName()).append('|').append(t.getMessage());
        }
        out.append("\nheaders=").append(reqHeaders.get(tag)).append('\n');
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

    // ---------------------------------------------------------------- 拆分前的旧实现（逐字拷贝）

public static java.util.List<String> oldFetchModelList(String baseUrl, String apiKey) throws Exception {
    String base = oldIsBlank(baseUrl) ? "" : baseUrl.trim();
    if (base.isEmpty()) throw new RuntimeException("请先填请求地址");
    while (base.endsWith("/")) base = base.substring(0, base.length() - 1);

    java.util.List<String> candidates = new java.util.ArrayList<>();
    candidates.add(oldEndpointFor(base, "/models"));
    String raw = base + "/models";
    if (!candidates.contains(raw)) candidates.add(raw);

    for (String tail : new String[]{"/chat/completions", "/completions", "/models"}) {
        if (base.endsWith(tail)) {
            String root = base.substring(0, base.length() - tail.length());
            if (root.isEmpty()) break;
            String fix = oldEndpointFor(root, "/models");
            if (!candidates.contains(fix)) candidates.add(fix);
            break;
        }
    }

    String lastErr = "";
    int lastCode = 0;

    int authCode = 0;
    String authEndpoint = "";
    String authDetail = "";
    for (String endpoint : candidates) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + (oldIsBlank(apiKey) ? "" : apiKey.trim()));
            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = oldReadAll(input);
            if (code >= 400) {
                lastCode = code;
                lastErr = "HTTP " + code + " " + oldSafeSnippet(text);

                if ((code == 401 || code == 403) && authCode == 0) {
                    authCode = code;
                    authEndpoint = endpoint;
                    authDetail = text;
                }
                continue;
            }
            JSONObject root;
            try {
                root = new JSONObject(text);
            } catch (Exception notJson) {

                lastErr = "返回的不是接口数据（像是网页）";
                lastCode = -1;
                continue;
            }
            JSONArray data = root.optJSONArray("data");
            if (data == null) data = root.optJSONArray("models");
            java.util.List<String> out = new java.util.ArrayList<>();
            if (data != null) {
                for (int i = 0; i < data.length(); i++) {
                    Object o = data.opt(i);
                    String id = null;
                    if (o instanceof JSONObject) {
                        id = ((JSONObject) o).optString("id", "");
                        if (id.isEmpty()) id = ((JSONObject) o).optString("name", "");
                    } else if (o != null) {
                        id = String.valueOf(o);
                    }
                    if (id != null && !id.trim().isEmpty()) out.add(id.trim());
                }
            }
            java.util.Collections.sort(out);
            if (out.isEmpty()) { lastErr = "接口没返回模型列表"; continue; }
            return out;
        } catch (Exception e) {
            lastErr = String.valueOf(e.getMessage());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    if (authCode != 0) return oldThrowHint(authCode, authEndpoint, authDetail);
    return oldThrowHint(lastCode, candidates.get(0), lastErr);
}

private static boolean oldIsBlank(String value) {
    return value == null || value.trim().isEmpty();
}

private static String oldReadAll(InputStream input) throws Exception {
    if (input == null) return "";
    StringBuilder builder = new StringBuilder();
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
            builder.append(line).append("\n");
        }
    }
    return builder.toString();
}

private static String oldSafeSnippet(String text) {
    if (text == null) return "";
    return text.length() > 180 ? text.substring(0, 180) : text;
}

private static String oldEndpointFor(String base, String suffix) {

    String b = base == null ? "" : base.trim();
    while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
    if (b.endsWith("/v1") || b.endsWith("/compatible-mode/v1")) {
        return b + suffix;
    }
    return b + "/v1" + suffix;
}

private static java.util.List<String> oldThrowHint(int code, String endpoint, String detail) {
    throw new RuntimeException(oldHintFor(code, endpoint, detail));
}

private static String oldHintFor(int code, String endpoint, String detail) {
    if (code == 401 || code == 403) {
        return "HTTP " + code + "：密钥无效或没权限。\n"
                + "· 请确认 API Key 完整（不要带引号/空格）且该账号已开通\n"
                + "· 地址： " + endpoint;
    }
    if (code == -1) {
        return "这个地址返回的是网页、不是接口数据。\n"
                + "· 你填的多半是「控制台/网页版」地址，不是 API 地址\n"
                + "· DeepSeek 官方 API 地址应填： https://api.deepseek.com/v1\n"
                + "· 别填 chat.deepseek.com 或 platform.deepseek.com";
    }
    if (code == 404) {
        return "HTTP 404：地址路径不对。\n"
                + "· 试过的地址： " + endpoint + "\n"
                + "· 多数服务商要带 /v1，例如 https://api.deepseek.com/v1\n"
                + "· 别把 /chat/completions 一起填进「请求地址」";
    }
    if (code == 429) {

        return "HTTP 429：被限流，或这个地址不是 API 接口。\n"
                + "· 稍等再试；若一直这样，检查地址对不对\n"
                + "· DeepSeek 官方应填： https://api.deepseek.com/v1";
    }
    if (code == 0) {
        return "连不上服务器：请检查网络/地址拼写。\n"
                + "· 试过的地址： " + endpoint + "\n"
                + "· " + detail;
    }
    return "HTTP " + code + " " + detail;
}
}
