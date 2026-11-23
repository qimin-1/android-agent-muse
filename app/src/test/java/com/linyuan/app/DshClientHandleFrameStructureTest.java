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
 * 锁住第 266 轮对 DshClient.handleFrame 的拆分：原来 62 行是一个 12 分支的帧分发器，其中 `rpc.result`
 * 与 `error` 两个分支各内联十几行逻辑；现在这两个分支各自成方法，分发器只剩 case → handler。
 *
 * <p>这是电脑端 WebSocket 的唯一入口：hello 要落连接状态、task.* 三态要收尾、rpc.result 必须把回调抛回主线程
 * （否则 UI 在 IO 线程被改）、error 必须把任务标失败并广播回原对话。分发漏一个 case 或回调不抛主线程，
 * 表现都是「界面上一直转圈」。
 */
public class DshClientHandleFrameStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/dsh/DshClient.java";

    private static final String SIG = "    private void handleFrame(JSONObject msg) {";

    private static final String SIG_RPC = "    private void handleRpcResult(JSONObject msg) {";

    private static final String SIG_ERR = "    private void handleErrorFrame(JSONObject msg) {";

    private static final String[] MAIN = {
            "String type = msg.optString(\"type\");",
            "try {",
            "switch (type) {",
            "case \"hello\":",
            "setState(\"connected\", DshStore.serverName(app).isEmpty()",
            "? DshStore.baseUrl(app) : DshStore.serverName(app));",
            "break;",
            "case \"snapshot\":",
            "handleSnapshot(msg);",
            "break;",
            "case \"task.accepted\":",
            "handleAccepted(msg);",
            "break;",
            "case \"task.event\":",
            "handleTaskEvent(msg);",
            "break;",
            "case \"task.done\":",
            "handleTaskFinished(msg, \"done\");",
            "break;",
            "case \"task.cancelled\":",
            "handleTaskFinished(msg, \"cancelled\");",
            "break;",
            "case \"task.error\":",
            "handleTaskFinished(msg, \"error\");",
            "break;",
            "case \"task.list\":",
            "handleTaskList(msg.optJSONArray(\"tasks\"));",
            "break;",
            "case \"approval.request\":",
            "handleApprovalRequest(msg);",
            "break;",
            "case \"approval.resolved\":",
            "handleApprovalResolved(msg);",
            "break;",
            "case \"rpc.result\": {",
            "handleRpcResult(msg);",
            "break;",
            "}",
            "case \"error\": {",
            "handleErrorFrame(msg);",
            "break;",
            "}",
            "case \"pong\":",
            "default:",
            "break;",
            "}",
            "} catch (Throwable t) {",
            "Log.w(TAG, DshClientText.frameFailed(type, String.valueOf(t.getMessage())));",
            "}",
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
    public void mainOnlyDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleFrame must stay small (was 62 lines): " + b.size(), b.size() <= 54);
        assertEquals("dispatch table changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsAllTwelveCases() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        for (String type : new String[]{"hello", "snapshot", "task.accepted", "task.event", "task.done",
                "task.cancelled", "task.error", "task.list", "approval.request", "approval.resolved",
                "rpc.result", "error"}) {
            assertTrue("case lost: " + type, all.contains("case \"" + type + "\":"));
        }
        assertTrue("unknown frames must be ignored", all.contains("case \"pong\":"));
    }

    @Test
    public void mainNoLongerTouchesCallbacksOrTasks() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not pop callbacks", all.contains("rpcCallbacks.remove("));
        assertFalse("main must not post to the main thread", all.contains("main.post("));
        assertFalse("main must not read tasks", all.contains("getDshTask("));
        assertFalse("main must not finish tasks", all.contains("finishDshTask("));
        assertFalse("main must not broadcast", all.contains("broadcastTask("));
    }

    @Test
    public void helpersFollowTheMainMethodInCaseOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_RPC, SIG_ERR}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rpcResultKeepsCallbackContract() {
        String b = bodyText(SIG_RPC);
        assertTrue(b.contains("RpcCallback cb = rpcCallbacks.remove(msg.optString(\"id\"));"));
        assertTrue(b.contains("if (cb != null) {"));
        assertTrue(b.contains("final boolean ok = msg.optBoolean(\"ok\", false);"));
        assertTrue(b.contains("final JSONObject result = msg.optJSONObject(\"result\");"));
        assertTrue(b.contains("final String error = msg.optString(\"error\", \"\");"));
        assertTrue(b.contains("main.post(() -> cb.onResult(ok, result, error));"));
    }

    @Test
    public void errorFrameKeepsTaskCleanup() {
        String b = bodyText(SIG_ERR);
        assertTrue(b.contains("String requestId = msg.optString(\"id\", \"\");"));
        assertTrue(b.contains("AppDatabase.DshTask t = requestId.isEmpty() ? null : db.getDshTask(requestId);"));
        assertTrue(b.contains("db.finishDshTask(requestId, \"error\", msg.optString(\"error\", DshClientText.remoteError()));"));
        assertTrue(b.contains("broadcastTask(t.conversationId, requestId, \"error\");"));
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