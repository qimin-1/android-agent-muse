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
 * 锁住第 229 轮对 AiClient.streamTurn 的拆分：原来 82 行里连做「取 StreamState 别名 → 请求日志 → 开连接 →
 * 4xx 处理 → 逐行读 SSE（usage 累加 + 分块解析）→ 中断判定 → 断开 → 结果组装 → 诊断日志」，现在主方法
 * 保留连接与异常语义，读流与分块交给 `readStreamResponse` / `pumpStreamChunks`。
 *
 * <p>这是一轮流式对话的心脏：`[DONE]` 要置 sawDone 并跳出、usage 只认 >0 的字段、单块 JSON 坏了要跳过
 * 不能整轮失败、中途 IOException 只要已经有内容就不算失败、finally 必须注销并断开连接。
 */
public class AiClientStreamTurnPumpStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SIG = "    private static StreamTurn streamTurn(AppSettings settings, String endpoint, JSONObject body,";

    private static final String SIG_READ = "    private static StreamUsage readStreamResponse(HttpURLConnection connection, StreamState st,";

    private static final String SIG_PUMP = "    private static void pumpStreamChunks(java.io.BufferedReader reader, StreamState st, ToolCallAssembler tools,";

    private static final String SIG_USAGE = "    private static final class StreamUsage {";

    private static final String[] MAIN = {
            "StreamTurn turn = new StreamTurn();",
            "StreamState st = new StreamState();",
            "final StringBuilder contentBuf = st.contentBuf;",
            "final StringBuilder reasoningBuf = st.reasoningBuf;",
            "final String[] finishReason = st.finishReason;",
            "final boolean[] sawDone = st.sawDone;",
            "final boolean[] sawFinish = st.sawFinish;",
            "final long sseStartAt = st.sseStartAt;",
            "final int[] cdCount = st.cdCount, cdMaxLen = st.cdMaxLen;",
            "final long[] cdFirstAt = st.cdFirstAt, cdLastAt = st.cdLastAt;",
            "final int[] rdCount = st.rdCount;",
            "StreamUsage usage = new StreamUsage();",
            "android.util.Log.i(\"VC_SDIAG\", StreamDiagText.iterationStart(iter, body.optString(\"model\"),",
            "body.opt(\"max_tokens\"), sendTools));",
            "HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();",
            "registerActiveConn(stopFlag, connection);",
            "try {",
            "configureStreamPost(connection, settings, body);",
            "int code = connection.getResponseCode();",
            "if (code >= 400) {",
            "String err = readAll(connection.getErrorStream());",
            "connection = resolveStreamError(err, code, settings, endpoint, body, connection,",
            "stopFlag, iter, sendTools);",
            "}",
            "usage = readStreamResponse(connection, st, turn.tools, listener, stopFlag);",
            "} catch (Exception e) {",
            "handleStreamFailure(e, stopFlag, turn, contentBuf);",
            "} finally {",
            "clearActiveConn(stopFlag, connection);",
            "connection.disconnect();",
            "}",
            "fillTurnFromState(turn, contentBuf, reasoningBuf, finishReason, sawDone, sawFinish, usage);",
            "if (!turn.stopped) {",
            "logStreamDiag(st, iter, contentBuf);",
            "}",
            "return turn;",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = mergedLines();
    }

    private static List<String> mergedLines() {
        List<String> out = new ArrayList<String>();
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                out.addAll(normalized(readLines(f)));
                out.add("");
                out.addAll(normalized(readLines(new File(f.getParentFile(), "AiStreamIo.java"))));
                out.add("");
                out.addAll(normalized(readLines(new File(f.getParentFile(), "AiDocIo.java"))));
                return out;
            }
            dir = dir.getParentFile();
        }
        fail("AiClient.java not found from " + new File("").getAbsolutePath());
        return out;
    }

    /** 外提后的机械变换还原成拆分前的文本：去掉 AiClient. 前缀、补回 private。 */
    private static List<String> normalized(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) {
            String n = l.replace("AiClient.", "")
                    .replace("AiStreamIo.", "").replace("AiDocIo.", "");
            if (n.startsWith("    static ")) n = "    private static " + n.substring(11);
            out.add(n);
        }
        return out;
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
    public void mainKeepsConnectionFlowAndAssemblesResult() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("streamTurn must stay under 60 lines (was 82): " + b.size(), b.size() <= 60);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerReadsSseLines() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build readers", all.contains("BufferedReader"));
        assertFalse("main must not parse SSE payloads", all.contains("SseLine.payload("));
        assertFalse("main must not accumulate usage inline", all.contains("prompt_tokens"));
    }

    private static List<String> panelLines() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, "src/main/java/com/linyuan/app/ai/AiStreamIo.java");
            if (f.isFile()) return normalized(readLines(f));
            dir = dir.getParentFile();
        }
        fail("AiStreamIo.java not found");
        return null;
    }

    @Test
    public void helpersFollowTheMainMethod() {
        // L-012：streamTurn/readStreamResponse/pumpStreamChunks 一起外提到 AiStreamIo。
        List<String> panel = panelLines();
        int main = panel.indexOf(SIG);
        int read = panel.indexOf(SIG_READ);
        int pump = panel.indexOf(SIG_PUMP);
        assertTrue("streamTurn 必须在外提类里", main >= 0);
        assertTrue("readStreamResponse must follow streamTurn", read > main);
        assertTrue("pumpStreamChunks must follow readStreamResponse", pump > read);
        assertTrue("StreamUsage carrier must stay in AiClient", sourceLines().indexOf(SIG_USAGE) >= 0);
    }

    @Test
    public void readerWrapsUtf8AndReturnsUsage() {
        String b = bodyText(SIG_READ);
        assertTrue(b.contains("new java.io.BufferedReader("));
        assertTrue(b.contains("new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)"));
        assertTrue(b.contains("StreamUsage usage = new StreamUsage();"));
        assertTrue(b.contains("pumpStreamChunks(reader, st, tools, listener, stopFlag, usage);"));
        assertTrue(b.contains("return usage;"));
    }

    @Test
    public void pumpKeepsDoneBreakUsageAndChunkDispatch() {
        String b = bodyText(SIG_PUMP);
        assertTrue(b.contains("while ((line = reader.readLine()) != null) {"));
        assertTrue(b.contains("if (stopFlag != null && stopFlag.get()) break;"));
        assertTrue(b.contains("String payload = SseLine.payload(line);"));
        assertTrue(b.contains("if (payload == null) continue;"));
        assertTrue(b.contains("if (SseLine.isDone(payload)) { st.sawDone[0] = true; break; }"));
        assertTrue(b.contains("try { chunk = new JSONObject(payload); } catch (Exception e) { continue; }"));
        assertTrue(b.contains("JSONObject usageChunk = chunk.optJSONObject(\"usage\");"));
        assertTrue(b.contains("if (upt > 0) usage.prompt = upt;"));
        assertTrue(b.contains("if (uct > 0) usage.completion = uct;"));
        assertTrue(b.contains("if (utt > 0 || upt > 0 || uct > 0) usage.sawUsage = true;"));
        assertTrue(b.contains("parseStreamChunk(chunk, st, tools, listener);"));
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