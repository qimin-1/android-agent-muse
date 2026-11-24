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
 * 锁住第 230 轮对 AiClient.gmStreamTurn 的拆分：原来 119 行里连做「建连与请求体 → 4xx 三种降级 → SSE
 * 逐行读（错误块/推理/正文/退化检测/时间戳/工具调用/用量）」，现在主方法只建连、判 4xx、调泵。
 *
 * <p>群聊成员的一轮发言全靠这里：400 且未限流 → 摘 stream_options 重发；拒绝 tools → 降级纯对话；
 * 带冷却的 4xx 要把 `@@CD:` 抛给上层；流内 error 块要当失败；退化重复计数器tripped 时置 repeatAbort；
 * usage 的 total 缺失时用 pt+ct 兜底。
 */
public class AiClientGmStreamTurnStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    /** r632 起群聊流式传输搬到 GmSpeakSupport。 */
    private static final String REL_SUPPORT = "src/main/java/com/linyuan/app/ai/GmSpeakSupport.java";

    private static final String SIG = "    static GmTurn gmStreamTurn(String endpoint, String apiKey, JSONObject body,";

    private static final String SIG_WRITE = "    private static void writeGmRequest(HttpURLConnection connection, String apiKey, JSONObject body)";

    private static final String SIG_ERROR = "    private static boolean handleGmHttpError(int code, String err, boolean usageWanted, boolean sendTools,";

    private static final String SIG_PUMP = "    private static void pumpGmChunks(java.io.BufferedReader sseReader, GmTurn turn, StringBuilder reasoningAll,";

    private static final String SIG_DELTA = "    private static void applyGmDelta(GmTurn turn, JSONObject delta, StringBuilder reasoningAll,";

    private static final String SIG_USAGE = "    private static void applyGmUsage(GmTurn turn, JSONObject usageChunk) {";

    private static final String[] MAIN = {
            "GmTurn turn = new GmTurn();",
            "turn.startedAt = System.currentTimeMillis();",
            "HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();",
            "try {",
            "writeGmRequest(connection, apiKey, body);",
            "int code = connection.getResponseCode();",
            "if (code >= 400) {",
            "String err = AiClient.readAll(connection.getErrorStream());",
            "if (handleGmHttpError(code, err, usageWanted, sendTools, turn)) {",
            "return turn;",
            "}",
            "}",
            "java.io.BufferedReader sseReader = new java.io.BufferedReader(",
            "new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));",
            "pumpGmChunks(sseReader, turn, reasoningAll, repeatGuard, repeatAbort, listener, stopFlag);",
            "} finally {",
            "connection.disconnect();",
            "}",
            "return turn;",
    };

    private static List<String> cache;

    private static List<String> supportCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readFrom(REL, "AiClient.java");
    }

    private static synchronized List<String> supportLines() {
        if (supportCache != null) return supportCache;
        return supportCache = readFrom(REL_SUPPORT, "GmSpeakSupport.java");
    }

    private static List<String> readFrom(String rel, String name) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(name + " not found from " + new File("").getAbsolutePath());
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
        List<String> lines = supportLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyConnectsChecksAndPumps() {
        List<String> b = bodyAt(supportLines(), signatureAt(supportLines(), SIG));
        assertTrue("gmStreamTurn must stay small (was 119 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsThePump() {
        String all = String.join("\n", bodyAt(supportLines(), signatureAt(supportLines(), SIG)));
        assertFalse("main must not read lines", all.contains("readLine()"));
        assertFalse("main must not parse deltas", all.contains("reasoning_content"));
        assertFalse("main must not accumulate usage", all.contains("prompt_tokens"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = supportLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_WRITE, SIG_ERROR, SIG_PUMP, SIG_DELTA, SIG_USAGE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void writeKeepsTimeoutsAndAuth() {
        String b = bodyText(SIG_WRITE);
        assertTrue(b.contains("connection.setConnectTimeout(60000);"));
        assertTrue(b.contains("connection.setReadTimeout(180000);"));
        assertTrue(b.contains("connection.setRequestProperty(\"Content-Type\", \"application/json\");"));
        assertTrue(b.contains("Bearer \" + (AiClient.isBlank(apiKey) ? \"\" : apiKey.trim())"));
        assertTrue(b.contains("body.toString().getBytes(StandardCharsets.UTF_8)"));
    }

    @Test
    public void errorHandlerKeepsThreeBranches() {
        String b = bodyText(SIG_ERROR);
        assertTrue(b.contains("if (usageWanted && code == 400 && !HttpErrorRules.isRateLimited(code, err)) {"));
        assertTrue(b.contains("turn.retryWithoutUsage = true;"));
        assertTrue(b.contains("return true;"));
        assertTrue(b.contains("if (sendTools && !HttpErrorRules.isRateLimited(code, err)"));
        assertTrue(b.contains("HttpErrorRules.isToolsRejection(code, err)"));
        assertTrue(b.contains("turn.retryWithoutTools = true;"));
        assertTrue(b.contains("int cooldown = HttpErrorRules.parseCooldownSeconds(err);"));
        assertTrue(b.contains("throw new RuntimeException(\"HTTP \" + code + \" @@CD:\" + cooldown + \" \" + AiClient.safeSnippet(err));"));
        assertTrue(b.contains("throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(err)));"));
    }

    @Test
    public void pumpKeepsStopDoneErrorAndDispatch() {
        String b = bodyText(SIG_PUMP);
        assertTrue(b.contains("if ((stopFlag != null && stopFlag.get()) || repeatAbort.get()) {"));
        assertTrue(b.contains("break"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("if (SseLine.isDone(payload)) {"));
        assertTrue(b.contains("break"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("try {"));
        assertTrue(b.contains("chunk = new JSONObject(payload);"));
        assertTrue(b.contains("} catch (Exception ignore) {"));
        assertTrue(b.contains("continue;"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("throw new RuntimeException(AiResponseErrors.upstreamError(em));"));
        assertTrue(b.contains("applyGmDelta(turn, delta, reasoningAll, repeatGuard, repeatAbort, listener);"));
        assertTrue(b.contains("if (usageChunk != null) {"));
        assertTrue(b.contains("applyGmUsage(turn, usageChunk)"));
        assertTrue(b.contains("}"));
    }

    @Test
    public void deltaKeepsRepeatGuardAndTimestamps() {
        String b = bodyText(SIG_DELTA);
        assertTrue(b.contains("if (rd.isEmpty()) {"));
        assertTrue(b.contains("rd = AiClient.safeOptString(delta, \"reasoning\")"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("if (!rd.isEmpty()) {"));
        assertTrue(b.contains("justTripped = repeatGuard.append(rd)"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("if (!justTripped && !cd.isEmpty()) {"));
        assertTrue(b.contains("justTripped = repeatGuard.append(cd)"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("turn.repeatTripped = true;"));
        assertTrue(b.contains("repeatAbort.set(true);"));
        assertTrue(b.contains("if (turn.firstTokenAt < 0L) {"));
        assertTrue(b.contains("turn.firstTokenAt = nowMs"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("turn.lastTokenAt = nowMs;"));
        assertTrue(b.contains("if (tcs != null) {"));
        assertTrue(b.contains("turn.tools.acceptAll(tcs)"));
        assertTrue(b.contains("}"));
    }

    @Test
    public void usageKeepsTotalFallback() {
        String b = bodyText(SIG_USAGE);
        assertTrue(b.contains("if (pt > 0) {"));
        assertTrue(b.contains("turn.promptTokens = pt"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("if (ct > 0) {"));
        assertTrue(b.contains("turn.completionTokens = ct"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("turn.totalTokens = tt;"));
        assertTrue(b.contains("turn.totalTokens = pt + ct;"));
        assertTrue(b.contains("if (pt > 0 || ct > 0 || tt > 0) {"));
        assertTrue(b.contains("turn.sawUsage = true"));
        assertTrue(b.contains("}"));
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
        fail("AiClient.java not found");
    }
}