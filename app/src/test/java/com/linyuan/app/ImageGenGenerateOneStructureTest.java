package com.linyuan.app;

import static org.junit.Assert.assertEquals;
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
 * 锁住 ai/ImageGen 的单张生图链路（第 167 轮把 generateOne 里的组包 / 发请求 / 解响应搬成
 * buildImagePayload / sendImageRequest / parseImageResponse）。
 *
 * <p>这段是「用户点一次生图」的全部网络行为：请求体字段错了模型收不到 prompt，
 * 鉴权头或超时开关错了会上报成「请求异常」，解响应分支写漏了会把 HTTP 500 当成成功。
 * 模拟器无外网，跑不到真链路，所以这里钉的是**拆分后的委托关系、语句顺序与各分支的落点**。
 */
public class ImageGenGenerateOneStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/ImageGen.java";
    private static final String SIG =
            "    public static GenResult generateOne(Context ctx, AppSettings settings, String prompt, String model, String size) {";

    private static final String[] HELPER_SIGS = {
        "    private static byte[] buildImagePayload(GenResult r, String prompt) throws Exception {",
        "    private static void sendImageRequest(HttpURLConnection conn, AppSettings settings, PoolKey pk,",
        "    private static GenResult parseImageResponse(Context ctx, GenResult r, int code, String text) {",
    };

    private static final String[] ALLOWED = {
        "GenResult r = new GenResult();",
        "r.prompt = prompt;",
        "r.model = nz(model, nz(settings == null ? null : settings.imageGenModel, MODEL_FAST));",
        "r.size = nz(size, SIZE_SQUARE);",
        "long t0 = System.currentTimeMillis();",
        "if (prompt == null || prompt.trim().isEmpty()) {",
        "r.error = ImageGenText.promptEmpty();",
        "return r;",
        "}",
        "PoolKey pk = nextKey();",
        "if (pk == null) {",
        "r.error = ImageGenText.poolEmpty();",
        "try {",
        "String endpoint = pk.baseUrl + \"/v1/images/generations\";",
        "byte[] payload = buildImagePayload(r, prompt);",
        "HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();",
        "sendImageRequest(conn, settings, pk, payload);",
        "int code = conn.getResponseCode();",
        "InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();",
        "String text = readAll(is);",
        "r.costMs = System.currentTimeMillis() - t0;",
        "return parseImageResponse(ctx, r, code, text);",
        "} finally {",
        "conn.disconnect();",
        "} catch (Exception e) {",
        "r.error = ImageGenText.requestFailed(e.getMessage());",
    };

    private static final String[][] REQUIRED = {
        {
            "JSONObject body = new JSONObject();",
            "body.put(\"model\", r.model);",
            "body.put(\"prompt\", prompt.trim());",
            "body.put(\"size\", r.size);",
            "return body.toString().getBytes(StandardCharsets.UTF_8);",
        },
        {
            "conn.setRequestMethod(\"POST\");",
            "conn.setConnectTimeout(timeout(settings, true));",
            "conn.setReadTimeout(timeout(settings, false));",
            "conn.setDoOutput(true);",
            "conn.setRequestProperty(\"Content-Type\", \"application/json\");",
            "conn.setRequestProperty(\"Authorization\", \"Bearer \" + pk.apiKey);",
            "OutputStream os = conn.getOutputStream();",
            "os.write(payload);",
            "os.flush();",
            "os.close();",
        },
        {
            "if (code < 200 || code >= 300) {",
            "r.error = ImageGenText.httpError(code, shortErr(text));",
            "JSONObject j = new JSONObject(text);",
            "JSONArray data = j.optJSONArray(\"data\");",
            "if (data == null || data.length() == 0) {",
            "r.error = ImageGenText.noImage(shortErr(text));",
            "JSONObject first = data.optJSONObject(0);",
            "String url = first == null ? \"\" : first.optString(\"url\", \"\");",
            "if (url.isEmpty()) {",
            "String b64 = first == null ? \"\" : first.optString(\"b64_json\", \"\");",
            "r.localPath = saveBase64(ctx, b64, r.model);",
            "if (!r.ok) r.error = ImageGenText.base64SaveFailed();",
            "r.error = ImageGenText.noUrl(shortErr(text));",
            "r.imageUrl = url;",
            "r.ok = true;",
        },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("ImageGen.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    /** 按方法名找声明（sendImageRequest 的签名跨两行），再按花括号配平取方法体。 */
    private static List<String> bodyOf(List<String> lines, String sig) {
        String name = nameOf(sig);
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if ((t.startsWith("private static ") || t.startsWith("public static "))
                    && t.contains(" " + name + "(")) {
                decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + name);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) {
            String t = l.trim();
            if (!t.isEmpty() && !t.startsWith("//") && !t.startsWith("*") && !t.startsWith("/*")) {
                out.add(t);
            }
        }
        return out;
    }

    @Test
    public void orchestratorIsSmallAndKeepsOnlyTheOriginalStatements() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("generateOne must stay small (was 82 lines): " + b.size(), b.size() <= 40);
        List<String> st = statements(b);
        List<String> allowed = Arrays.asList(ALLOWED);
        for (String s : st) {
            assertTrue("unexpected statement in generateOne: " + s, allowed.contains(s));
        }
        // 33 条 = 检查器里的 34 条去掉方法末尾那个收尾的 }
        assertEquals("generateOne statement count changed (delegation is 1:1)", 33, st.size());
    }

    @Test
    public void orchestratorRunsItsStepsInOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        String[] order = {
            "if (prompt == null || prompt.trim().isEmpty()) {",
            "PoolKey pk = nextKey();",
            "if (pk == null) {",
            "String endpoint = pk.baseUrl + \"/v1/images/generations\";",
            "byte[] payload = buildImagePayload(r, prompt);",
            "HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();",
            "sendImageRequest(conn, settings, pk, payload);",
            "int code = conn.getResponseCode();",
            "String text = readAll(is);",
            "r.costMs = System.currentTimeMillis() - t0;",
            "return parseImageResponse(ctx, r, code, text);",
            "conn.disconnect();",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("step missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        List<String> gen = bodyOf(lines, SIG);
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            int decl = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private static ") && t.contains(" " + name + "(")) decl++;
            }
            assertEquals("declaration count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, occurrences(gen, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("generateOne not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            int at = -1;
            for (int i = 0; i < lines.size(); i++) {
                String t = lines.get(i).trim();
                if (t.startsWith("private static ") && t.contains(" " + name + "(")) at = i;
            }
            assertTrue("helper not found after generateOne: " + name, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helper, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void payloadCarriesModelPromptAndSize() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        assertEquals("必须按 model / prompt / size 三段组包", 3, occurrences(b, "body.put("));
        assertTrue("prompt 要去首尾空白",
                indexOfFrom(b, "body.put(\"prompt\", prompt.trim());", 0) >= 0);
        assertTrue("请求体必须序列化成 UTF-8 字节",
                indexOfFrom(b, "getBytes(StandardCharsets.UTF_8)", 0) >= 0);
    }

    @Test
    public void requestIsPostWithBearerAuthAndBothTimeouts() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int method = indexOfFrom(b, "conn.setRequestMethod(\"POST\");", 0);
        int connect = indexOfFrom(b, "conn.setConnectTimeout(timeout(settings, true));", 0);
        int read = indexOfFrom(b, "conn.setReadTimeout(timeout(settings, false));", 0);
        int auth = indexOfFrom(b, "conn.setRequestProperty(\"Authorization\", \"Bearer \" + pk.apiKey);", 0);
        int write = indexOfFrom(b, "os.write(payload);", 0);
        int close = indexOfFrom(b, "os.close();", 0);
        assertTrue("POST 必须是第一步", method >= 0);
        assertTrue("连接超时用 quick 开关", connect > method);
        assertTrue("读超时不跟着 be quick", read > connect);
        assertTrue("鉴权头要在写 body 之前", auth > read);
        assertTrue("写完要 flush 再关", write > auth && close > write);
    }

    @Test
    public void everyOutcomeBranchReturnsItsOwnGenResult() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[2]);
        String[] order = {
            "if (code < 200 || code >= 300) {",
            "r.error = ImageGenText.httpError(code, shortErr(text));",
            "JSONArray data = j.optJSONArray(\"data\");",
            "if (data == null || data.length() == 0) {",
            "r.error = ImageGenText.noImage(shortErr(text));",
            "String url = first == null ? \"\" : first.optString(\"url\", \"\");",
            "if (url.isEmpty()) {",
            "r.localPath = saveBase64(ctx, b64, r.model);",
            "r.ok = r.localPath != null;",
            "if (!r.ok) r.error = ImageGenText.base64SaveFailed();",
            "r.error = ImageGenText.noUrl(shortErr(text));",
            "r.imageUrl = url;",
            "r.ok = true;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("outcome branch broken: " + needle, at >= 0);
            from = at + 1;
        }
        assertEquals("五条路都要 return r", 5, occurrences(b, "return r;"));
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("generateOne");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") || t.startsWith("public ")) {
                if (t.contains(" " + name + "(")) decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty() || t.startsWith("@Override")) continue;
            boolean close = t.startsWith("}");
            if (close) depth--;
            if (depth < 0) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            if (close || (!t.startsWith("//") && !isContinuation(prev, t))) {
                if (ind != 8 + 4 * depth) bad.add(i + 1);
            }
            if (close) depth++;
            depth += count(l, '{') - count(l, '}');
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith(".");
    }
}
