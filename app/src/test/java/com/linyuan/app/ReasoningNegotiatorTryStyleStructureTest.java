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
 * 锁住第 268 轮对 ReasoningNegotiator.tryStyle（带 valueIndex 的那个重载）的拆分：
 * 原来 61 行里「规范化 baseUrl → 拼探针请求体 → POST → 看状态码 → 逐行读 SSE 找 reasoning」连读，
 * 现在规范化、拼体、POST、读流各成一个方法。
 *
 * <p>这个探针决定「这家上游到底认哪种思考参数」：请求体必须是那道固定题（各风格可比）、stream=true、
 * max_tokens=4096；超时是 15s 连接 / 45s 读；只要 delta 里 `reasoning_content` 或 `reasoning` 任一非空
 * 就判这个风格可用。阈值或字段名走动会让整条协商链选错参数，最终表现是「思考等级设了没用」。
 */
public class ReasoningNegotiatorTryStyleStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/ReasoningNegotiator.java";

    private static final String SIG = "    private static boolean tryStyle(String baseUrl, String apiKey, String model, Style style, int level,";

    private static final String SIG_TRIM = "    private static String trimBase(String baseUrl) {";

    private static final String SIG_BODY = "    private static JSONObject buildProbeBody(String model, Style style, int level, int valueIndex) throws Exception {";

    private static final String SIG_POST = "    private static HttpURLConnection postProbe(String base, String apiKey, JSONObject body) throws Exception {";

    private static final String SIG_READ = "    private static boolean readReasoningFound(HttpURLConnection conn) throws Exception {";

    private static final String[] MAIN = {
            "HttpURLConnection conn = null;",
            "try {",
            "String base = trimBase(baseUrl);",
            "JSONObject body = buildProbeBody(model, style, level, valueIndex);",
            "conn = postProbe(base, apiKey, body);",
            "if (conn.getResponseCode() >= 400) return false;",
            "return readReasoningFound(conn);",
            "} catch (Exception e) {",
            "return false;",
            "} finally {",
            "if (conn != null) conn.disconnect();",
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
        fail("ReasoningNegotiator.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyChainsFourStages() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("tryStyle must stay small (was 61 lines): " + b.size(), b.size() <= 16);
        assertEquals("probe statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerTouchesHttpInternals() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not open connections", all.contains("openConnection("));
        assertFalse("main must not set headers", all.contains("setRequestProperty("));
        assertFalse("main must not read the stream", all.contains("readLine("));
        assertFalse("main must not build the body", all.contains("new JSONObject()"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TRIM, SIG_BODY, SIG_POST, SIG_READ}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void trimBaseStripsAllTrailingSlashes() {
        String b = bodyText(SIG_TRIM);
        assertTrue(b.contains("String base = baseUrl == null ? \"\" : baseUrl.trim();"));
        assertTrue(b.contains("while (base.endsWith(\"/\")) base = base.substring(0, base.length() - 1);"));
        assertTrue(b.contains("return base;"));
    }

    @Test
    public void probeBodyKeepsRiddleAndLimits() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("body.put(\"model\", model == null ? \"\" : model.trim());"));
        assertTrue(b.contains("A farmer must take a wolf, a sheep and a cabbage across a river."));
        assertTrue(b.contains("Give the complete sequence of crossings and explain why each step must be done that way."));
        assertTrue(b.contains("body.put(\"stream\", true);"));
        assertTrue(b.contains("body.put(\"max_tokens\", 4096);"));
        assertTrue(b.contains("style.apply(body, level, valueIndex);"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void postKeepsTimeoutsAndBearer() {
        String b = bodyText(SIG_POST);
        assertTrue(b.contains("new URL(base + \"/chat/completions\").openConnection()"));
        assertTrue(b.contains("conn.setConnectTimeout(15000);"));
        assertTrue(b.contains("conn.setReadTimeout(45000);"));
        assertTrue(b.contains("conn.setRequestProperty(\"Content-Type\", \"application/json\");"));
        assertTrue(b.contains("conn.setRequestProperty(\"Authorization\", \"Bearer \" + (apiKey == null ? \"\" : apiKey.trim()));"));
        assertTrue(b.contains("os.write(body.toString().getBytes(StandardCharsets.UTF_8));"));
        assertTrue(b.contains("return conn;"));
    }

    @Test
    public void readKeepsBothReasoningFieldsAndDone() {
        String b = bodyText(SIG_READ);
        assertTrue(b.contains("String payload = SseLine.payload(line);"));
        assertTrue(b.contains("if (SseLine.isDone(payload)) break;"));
        assertTrue(b.contains("JSONObject delta = chs.getJSONObject(0).optJSONObject(\"delta\");"));
        assertTrue(b.contains("String rd = delta.optString(\"reasoning_content\", \"\");"));
        assertTrue(b.contains("if (rd.isEmpty()) rd = delta.optString(\"reasoning\", \"\");"));
        assertTrue(b.contains("if (!rd.isEmpty()) { found = true; break; }"));
        assertTrue(b.contains("reader.close();"));
        assertTrue(b.contains("return found;"));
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
        fail("ReasoningNegotiator.java not found");
    }
}