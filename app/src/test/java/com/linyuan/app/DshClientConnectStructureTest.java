package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 241 轮对 DshClient.connect 的拆分：原来 73 行里 48 行是匿名 WebSocketListener（五个回调），
 * 现在握手请求进 `buildWsRequest`、回调进命名内部类 `ConnectListener`，主方法只剩五道守卫与一次建连。
 *
 * <p>电脑配对的长连接是手机端所有远程能力的唯一通道：只许 HTTPS、令牌为空要报错并让用户重配对、
 * 旧连接必须先 cancel、onOpen 要防陈旧 socket 并复位退避、1008/401/403 表示配对被吊销（不再重连），
 * 其余失败才走退避重连。
 */
public class DshClientConnectStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/dsh/DshClient.java";

    private static final String SIG = "    private synchronized void connect() {";

    private static final String SIG_REQ = "    private static Request buildWsRequest(String wsUrl, String token) {";

    private static final String SIG_LISTENER = "    private final class ConnectListener extends WebSocketListener {";

    private static final String[] MAIN = {
            "if (!DshStore.isPaired(app)) {",
            "setState(\"unpaired\", DshClientText.unpairedDetail());",
            "return;",
            "}",
            "String base = DshStore.baseUrl(app);",
            "if (!base.startsWith(\"https://\")) {",
            "setState(\"error\", DshClientText.httpsOnly(base));",
            "return;",
            "}",
            "String wsUrl = \"wss://\" + base.substring(\"https://\".length()) + \"/companion/ws\";",
            "String token = DshStore.token(app);",
            "if (token.isEmpty()) {",
            "setState(\"error\", DshClientText.tokenReadFailed());",
            "return;",
            "}",
            "WebSocket previous = ws;",
            "if (previous != null) { try { previous.cancel(); } catch (Throwable ignored) { } }",
            "setState(\"connecting\", DshClientText.connecting(base));",
            "Request req = buildWsRequest(wsUrl, token);",
            "final WebSocket[] holder = new WebSocket[1];",
            "holder[0] = http.newWebSocket(req, new ConnectListener(holder));",
            "ws = holder[0];",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("DshClient.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainKeepsFiveGuardsThenConnects() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("connect must stay small (was 73 lines): " + b.size(), b.size() <= 28);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsTheListener() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not implement callbacks", all.contains("onFailure"));
        assertFalse("main must not build request inline", all.contains("new Request.Builder()"));
        assertFalse("main must not schedule reconnects", all.contains("scheduleReconnect"));
    }

    @Test
    public void requestAndListenerFollowConnect() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int req = signatureAt(lines, SIG_REQ);
        int listener = signatureAt(lines, SIG_LISTENER);
        assertTrue("request builder must follow connect", req > main);
        assertTrue("listener must follow the request builder", listener > req);
    }

    @Test
    public void requestKeepsBearerHeader() {
        String b = bodyText(SIG_REQ);
        assertTrue(b.contains("return new Request.Builder()"));
        assertTrue(b.contains(".url(wsUrl)"));
        assertTrue(b.contains(".header(\"Authorization\", \"Bearer \" + token)"));
        assertTrue(b.contains(".build();"));
    }

    @Test
    public void listenerOpensOnceAndResetsBackoff() {
        String b = bodyText(SIG_LISTENER);
        assertTrue(b.contains("private final WebSocket[] holder;"));
        assertTrue(b.contains("if (ws != holder[0]) { try { webSocket.close(1000, \"stale\"); } catch (Throwable ignored) { } return; }"));
        assertTrue(b.contains("backoffMs = 1000;"));
        assertTrue(b.contains("? DshStore.baseUrl(app) : DshStore.serverName(app));"));
        assertTrue(b.contains("requestTaskList();"));
    }

    @Test
    public void listenerDispatchesFramesOffThread() {
        String b = bodyText(SIG_LISTENER);
        assertTrue(b.contains("try { msg = new JSONObject(text); } catch (Throwable t) { return; }"));
        assertTrue(b.contains("io.execute(() -> handleFrame(msg));"));
        assertTrue(b.contains("try { webSocket.close(1000, null); } catch (Throwable ignored) { }"));
    }

    @Test
    public void listenerDistinguishesRevocationFromDrop() {
        String b = bodyText(SIG_LISTENER);
        assertTrue(b.contains("if (ws == holder[0]) ws = null;"));
        assertTrue(b.contains("if (code == 1008) {"));
        assertTrue(b.contains("setState(\"revoked\", DshClientText.revokedDetail());"));
        assertTrue(b.contains("if (code == 401 || code == 403) {"));
        assertTrue(b.contains("setState(\"revoked\", DshClientText.pairExpired(code));"));
        assertTrue(b.contains("Log.w(TAG, DshClientText.connectFailedLog(msg, code));"));
        assertTrue(b.contains("setState(\"disconnected\", msg);"));
        assertEquals("both drop paths must reconnect", 2,
                b.split("scheduleReconnect\\(\\);", -1).length - 1);
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("DshClient.java not found");
    }
}