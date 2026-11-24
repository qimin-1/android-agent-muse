package com.linyuan.app.ai;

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
 * 锁住第 175 轮对 AiClient.buildImplementationDoc 的拆分：原来 111 行的「拼请求 → 建连接 →
 * 判 HTTP 错 → 非流式读一次 / 流式读 SSE → 错误文案」现在压成 13 行骨架，细节各归 7 个私有方法。
 *
 * <p>这条链路决定「导出 → 大模型提炼实施方案」能不能出文档：模型名兜底、max_tokens、reasoning
 * 协商、401/403 的人话提示、SSE 里 reasoning_content 与 content 的分流、超长/临时故障的建议文案，
 * 哪一样挪丢了用户都会直接看到报错或空文档，所以这里逐条钉住位置与内容。
 */
public class AiClientBuildImplementationDocStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String[] MAIN_SIG = {
        "    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,",
        "                                                String roomTitle, String docRoleSpeech,",
        "                                                String discussion,",
        "                                                java.util.concurrent.atomic.AtomicBoolean stopFlag,",
        "                                                int thinkLevel, StreamListener streamListener) throws Exception {",
    };

    private static final String[] SHORT_SIG = {
        "    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,",
        "                                                String roomTitle, String docRoleSpeech,",
        "                                                String discussion,",
        "                                                java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {",
    };

    private static final String[] THINK_SIG = {
        "    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,",
        "                                                String roomTitle, String docRoleSpeech,",
        "                                                String discussion,",
        "                                                java.util.concurrent.atomic.AtomicBoolean stopFlag,",
        "                                                int thinkLevel) throws Exception {",
    };

    private static final String[] MAIN_BODY = {
        "String base = isBlank(baseUrl) ? \"https://dashscope.aliyuncs.com/compatible-mode/v1\" : baseUrl.trim();",
        "String endpoint = endpointFor(base, \"/chat/completions\");",
        "JSONObject body = buildDocRequestBody(model, baseUrl, roomTitle, docRoleSpeech, discussion,",
        "thinkLevel, streamListener != null);",
        "HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();",
        "try {",
        "prepareDocConnection(connection, apiKey, body);",
        "throwIfDocHttpError(connection, apiKey, endpoint);",
        "if (streamListener == null) return readDocOnce(connection);",
        "return readDocStream(connection, stopFlag, streamListener);",
        "} finally {",
        "connection.disconnect();",
        "}",
    };

    private static final String[] HELPERS = {
        "buildDocRequestBody", "prepareDocConnection", "throwIfDocHttpError",
        "readDocOnce", "readDocStream", "throwIfDocStreamError",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = mergedLines();
    }

    private static List<String> mergedLines() {
        File f = sourceFile();
        List<String> out = new ArrayList<String>(normalized(readLines(f)));
        out.add("");
        out.addAll(normalized(readLines(new File(f.getParentFile(), "AiDocIo.java"))));
        out.add("");
        out.addAll(normalized(readLines(new File(f.getParentFile(), "AiStreamIo.java"))));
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

    private static File sourceFile() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return f;
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return f2;
            dir = dir.getParentFile();
        }
        fail("AiClient.java not found from " + new File("").getAbsolutePath());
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

    /** 按多行签名精确定位（buildImplementationDoc 有 3 个重载）。 */
    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            boolean same = true;
            for (int k = 0; k < sig.length; k++) {
                if (!lines.get(i + k).equals(sig[k])) {
                    same = false;
                    break;
                }
            }
            if (same) {
                if (hit >= 0) fail("signature appears more than once: " + sig[0].trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyOf(List<String> lines, String[] sig) {
        int decl = signatureAt(lines, sig);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig[0].trim());
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private static ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static void assertInOrder(List<String> body, String... needles) {
        int from = 0;
        for (String needle : needles) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        assertTrue("main must stay small (was 111 lines): " + b.size(), b.size() <= 16);
        assertEquals("main statement list changed",
                Arrays.asList(MAIN_BODY), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<String> expected = new ArrayList<String>(Arrays.asList(MAIN_BODY));
        expected.add(4, "");
        List<String> actual = new ArrayList<String>();
        for (String l : b) actual.add(l.trim());
        assertEquals("main 的空行布局变了", expected, actual);
    }

    @Test
    public void shortOverloadsStillDelegateToFullOne() {
        List<String> lines = sourceLines();
        List<String> eight = statements(bodyOf(lines, SHORT_SIG));
        List<String> nine = statements(bodyOf(lines, THINK_SIG));
        assertEquals(1, eight.size());
        assertEquals(1, nine.size());
        assertEquals("return buildImplementationDoc(model, baseUrl, apiKey, roomTitle, docRoleSpeech,"
                + " discussion, stopFlag, 0, null);", eight.get(0));
        assertEquals("return buildImplementationDoc(model, baseUrl, apiKey, roomTitle, docRoleSpeech,"
                + " discussion, stopFlag, thinkLevel, null);", nine.get(0));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = declIndex(lines, name);
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("call count for " + name, 1, calls);
            assertTrue("declaration after main: " + name, decl > 0);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, MAIN_SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void bodyBuilderKeepsRequestShape() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static JSONObject buildDocRequestBody(String model, String baseUrl, String roomTitle,"});
        assertInOrder(b,
                "final String sysText = ImplementationDocPrompt.build(",
                "JSONArray messages = new JSONArray();",
                "messages.put(new JSONObject().put(\"role\", \"system\").put(\"content\", sysText));",
                "messages.put(new JSONObject().put(\"role\", \"user\").put(\"content\",",
                "JSONObject body = new JSONObject();",
                "body.put(\"model\", isBlank(model) ? \"deepseek-v4-flash-0731\" : model.trim());",
                "body.put(\"messages\", messages);",
                "body.put(\"stream\", stream);",
                "body.put(\"temperature\", 0.3);",
                "body.put(\"max_tokens\", 110000);",
                "ReasoningNegotiator.applyReasoning(body, baseUrl, model, thinkLevel, 0);",
                "return body;");
    }

    @Test
    public void connectionPrepWritesTimeoutAndAuth() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "prepareDocConnection");
        List<String> b = bodyOf(all, new String[]{
            all.get(decl), all.get(decl + 1)});
        assertInOrder(b,
                "connection.setRequestMethod(\"POST\");",
                "connection.setConnectTimeout(60000);",
                "connection.setReadTimeout(600000);",
                "connection.setDoOutput(true);",
                "connection.setRequestProperty(\"Content-Type\", \"application/json\");",
                "connection.setRequestProperty(\"Authorization\", \"Bearer \" + (isBlank(apiKey) ? \"\" : apiKey.trim()));",
                "OutputStream output = connection.getOutputStream();",
                "output.write(body.toString().getBytes(StandardCharsets.UTF_8));",
                "output.flush();",
                "output.close();");
    }

    @Test
    public void httpErrorOnlyThrowsFromFourHundredOn() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "throwIfDocHttpError");
        List<String> b = bodyOf(all, new String[]{all.get(decl), all.get(decl + 1)});
        assertInOrder(b,
                "int code = connection.getResponseCode();",
                "if (code < 400) return;",
                "String err = readAll(connection.getErrorStream());",
                "if (code == 401 || code == 403) {",
                "boolean emptyKey = isBlank(apiKey);",
                "throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(err)));");
        assertTrue("401/403 的说明不能丢",
                indexOfFrom(b, "AiResponseErrors.authError(code, emptyKey, endpoint)", 0) > 0);
    }

    @Test
    public void oncePathParsesChoicesAndMessage() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "readDocOnce");
        List<String> b = bodyOf(all, new String[]{all.get(decl)});
        assertInOrder(b,
                "String responseText = readAll(connection.getInputStream());",
                "JSONObject root = new JSONObject(responseText);",
                "JSONArray choices = root.optJSONArray(\"choices\");",
                "AiResponseErrors.missingChoices()",
                "JSONObject message = choices.getJSONObject(0).optJSONObject(\"message\");",
                "AiResponseErrors.missingMessage()",
                "String content = safeOptString(message, \"content\").trim();",
                "AiResponseErrors.docEmpty()",
                "return content;");
    }

    @Test
    public void streamPathParsesDeltasAndDone() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "readDocStream");
        List<String> b = bodyOf(all, new String[]{all.get(decl), all.get(decl + 1), all.get(decl + 2)});
        assertInOrder(b,
                "StringBuilder contentAll = new StringBuilder();",
                "StringBuilder reasoningAll = new StringBuilder();",
                "String sseLine;",
                "while ((sseLine = sseReader.readLine()) != null) {",
                "if (stopFlag != null && stopFlag.get()) break;",
                "String payload = SseLine.payload(sseLine);",
                "if (payload == null) continue;",
                "if (SseLine.isDone(payload)) break;",
                "JSONObject chunk;",
                "JSONObject errObj = chunk.optJSONObject(\"error\");",
                "JSONArray chs = chunk.optJSONArray(\"choices\");",
                "JSONObject delta = chs.getJSONObject(0).optJSONObject(\"delta\");",
                "String rd = safeOptString(delta, \"reasoning_content\");",
                "if (rd.isEmpty()) rd = safeOptString(delta, \"reasoning\");",
                "streamListener.onReasoningDelta(rd);",
                "String cd = safeOptString(delta, \"content\");",
                "streamListener.onContentDelta(cd);",
                "String content = contentAll.toString().trim();",
                "return content;");
    }

    @Test
    public void streamErrorDelegatesInsteadOfInliningAdvice() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "readDocStream");
        List<String> b = bodyOf(all, new String[]{all.get(decl), all.get(decl + 1), all.get(decl + 2)});
        assertTrue("流里的 error 对象要交给专用方法",
                b.contains("            if (errObj != null) throwIfDocStreamError(errObj);"));
        assertFalse("错误文案不该再内联", indexOfFrom(b, "String advice", 0) >= 0);
        assertFalse("上游报错的拼装不该再内联",
                indexOfFrom(b, "上游返回错误", 0) >= 0);
    }

    @Test
    public void streamErrorThrowsUpstreamMessage() {
        List<String> all = sourceLines();
        int decl = declIndex(all, "throwIfDocStreamError");
        List<String> b = bodyOf(all, new String[]{all.get(decl)});
        assertInOrder(b,
                "String em = safeOptString(errObj, \"message\");",
                "if (em.isEmpty()) em = errObj.toString();",
                "throw new RuntimeException(AiResponseErrors.upstreamErrorWithAdvice(em));");
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), MAIN_SIG)) {
            assertFalse("bare block scope is back", l.trim().equals("{"));
        }
    }

    @Test
    public void fileStaysLfOnly() {
        try {
            String text = new String(Files.readAllBytes(sourceFile().toPath()), StandardCharsets.UTF_8);
            assertFalse("AiClient.java must stay LF-only", text.indexOf('\r') >= 0);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<Integer> bad = indentOffenders(lines, signatureAt(lines, MAIN_SIG));
        assertTrue("buildImplementationDoc: " + bad, bad.isEmpty());
        for (String name : HELPERS) {
            bad = indentOffenders(lines, declIndex(lines, name));
            assertTrue(name + ": " + bad, bad.isEmpty());
        }
    }

    /** 4 空格一档，子块 = 语句首行 + 4，收块行 = 开块行；跨行续写不查缩进。 */
    private static List<Integer> indentOffenders(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(8);
        opener.add(4);
        String prev = "";
        int stmtInd = 4;
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) continue;
            boolean cont = isContinuation(prev, t);
            if (!cont) stmtInd = ind;
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            for (int k = 0; k < Math.min(lead, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            int net = count(body, '{') - count(body, '}');
            if (net > 0) {
                for (int k = 0; k < net; k++) {
                    child.add(stmtInd + 4);
                    opener.add(stmtInd);
                }
            } else if (net < 0) {
                for (int k = 0; k < Math.min(-net, child.size() - 1); k++) {
                    child.remove(child.size() - 1);
                    opener.remove(opener.size() - 1);
                }
            }
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||") || prev.endsWith("|")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith("|")
                || cur.startsWith(".");
    }
}
