package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 330 轮把 AiClient 的模型目录集群搬进 ai/AiModelCatalog：testModel（试打一个模型）、fetchModelList
 * （多候选地址拉模型列表）、normalizeModelBaseUrl / buildModelCandidates / fetchModelsFromEndpoint /
 * interpretModelResponse / parseModelIds / EndpointOutcome / throwHint / hintFor。
 *
 * <p>契约：试打发 max_tokens=5 的「hi」，200 回「✅ 可用」、429 回「⚠️ 限流」；拉列表按 根/models → 原样 →
 * 剥尾巴 的顺序试，401/403 优先于普通错误给出「密钥无效」提示；网页冒充接口回「返回的不是接口数据」。
 * AiClient 只保留两条公开 API 转调；HTTP 小工具留在 AiClient、以包内可见方式复用。
 */
public class AiModelCatalogStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String CAT_REL = "src/main/java/com/linyuan/app/ai/AiModelCatalog.java";

    private static final String AI_TEST = "    public static String testModel(String baseUrl, String apiKey, String model) {";

    private static final String AI_LIST = "    public static java.util.List<String> fetchModelList(String baseUrl, String apiKey) throws Exception {";

    private static final String CAT_TEST = "    public static String testModel(String baseUrl, String apiKey, String model) {";

    private static final String CAT_LIST = "    public static java.util.List<String> fetchModelList(String baseUrl, String apiKey) throws Exception {";

    private static List<String> cacheAi;

    private static List<String> cacheCat;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> catLines() {
        if (cacheCat == null) cacheCat = readLines(CAT_REL);
        return cacheCat;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void aiClientKeepsOnlyTwoPublicDelegates() {
        List<String> a = aiLines();
        assertEquals("return AiModelCatalog.testModel(baseUrl, apiKey, model);", body(a, AI_TEST).trim());
        assertEquals("return AiModelCatalog.fetchModelList(baseUrl, apiKey);", body(a, AI_LIST).trim());
        String all = String.join("\n", a);
        assertFalse("catalog internals must have moved", all.contains("class EndpointOutcome"));
        assertFalse(all.contains("private static String hintFor("));
        assertFalse(all.contains("buildModelCandidates(base)"));
    }

    @Test
    public void aiClientWidensOnlyTheHttpHelpers() {
        String all = String.join("\n", aiLines());
        assertTrue(all.contains("    static String endpointFor(String base, String suffix) {"));
        assertTrue(all.contains("    static String readAll(InputStream input) throws Exception {"));
        assertTrue(all.contains("    static String safeSnippet(String text) {"));
        assertTrue(all.contains("    static boolean isBlank(String value) {"));
    }

    @Test
    public void catalogKeepsClusterInOrder() {
        List<String> c = catLines();
        int prev = -1;
        for (String sig : new String[]{
                CAT_TEST,
                CAT_LIST,
                "    private static String normalizeModelBaseUrl(String baseUrl) {",
                "    private static java.util.List<String> buildModelCandidates(String base) {",
                "    private static EndpointOutcome fetchModelsFromEndpoint(String endpoint, String apiKey) {",
                "    private static EndpointOutcome interpretModelResponse(String endpoint, int code, String text) {",
                "    private static java.util.List<String> parseModelIds(String text) {",
                "    private static final class EndpointOutcome {",
                "    private static java.util.List<String> throwHint(int code, String endpoint, String detail) {",
                "    private static String hintFor(int code, String endpoint, String detail) {",
        }) {
            int p = at(c, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", c).contains("public final class AiModelCatalog {"));
    }

    @Test
    public void testModelKeepsProbesAndVerdicts() {
        String b = body(catLines(), CAT_TEST);
        assertTrue(b.contains("String endpoint = AiClient.endpointFor(base, \"/chat/completions\");"));
        assertTrue(b.contains("body.put(\"max_tokens\", 5);"));
        assertTrue(b.contains("body.put(\"stream\", false);"));
        assertTrue(b.contains("connection.setConnectTimeout(20000);"));
        assertTrue(b.contains("connection.setReadTimeout(45000);"));
        assertTrue(b.contains("if (code == 200) return \"✅ 可用\";"));
        assertTrue(b.contains("String snip = AiClient.safeSnippet(t);"));
        assertTrue(b.contains("if (code == 429) return \"⚠️ 限流（稍后重试）\";"));
        assertTrue(b.contains("return \"❌ HTTP \" + code + (snip.isEmpty() ? \"\" : \" \" + snip);"));
        assertTrue(b.contains("return \"❌ \" + e.getMessage();"));
    }

    @Test
    public void fetchListKeepsCandidateOrderAndAuthPriority() {
        String b = body(catLines(), CAT_LIST);
        assertTrue(b.contains("String base = normalizeModelBaseUrl(baseUrl);"));
        assertTrue(b.contains("java.util.List<String> candidates = buildModelCandidates(base);"));
        assertTrue(b.contains("if (outcome.models != null) return outcome.models;"));
        assertTrue(b.contains("if (outcome.authCode != 0 && authCode == 0) {"));
        assertTrue(b.contains("if (authCode != 0) return throwHint(authCode, authEndpoint, authDetail);"));
        assertTrue(b.contains("return throwHint(lastCode, candidates.get(0), lastErr);"));
        String cand = body(catLines(), "    private static java.util.List<String> buildModelCandidates(String base) {");
        assertTrue(cand.contains("candidates.add(AiClient.endpointFor(base, \"/models\"));"));
        assertTrue(cand.contains("for (String tail : new String[]{\"/chat/completions\", \"/completions\", \"/models\"}) {"));
    }

    @Test
    public void parseKeepsJsonShapesAndSort() {
        String b = body(catLines(), "    private static java.util.List<String> parseModelIds(String text) {");
        assertTrue(b.contains("root = new JSONObject(text);"));
        assertTrue(b.contains("} catch (Exception notJson) {"));
        assertTrue(b.contains("JSONArray data = root.optJSONArray(\"data\");"));
        assertTrue(b.contains("if (data == null) data = root.optJSONArray(\"models\");"));
        assertTrue(b.contains("id = ((JSONObject) o).optString(\"id\", \"\");"));
        assertTrue(b.contains("if (id.isEmpty()) id = ((JSONObject) o).optString(\"name\", \"\");"));
        assertTrue(b.contains("java.util.Collections.sort(out);"));
        assertTrue(b.contains("return out;"));
    }

    @Test
    public void hintsKeepEveryDiagnosis() {
        String b = body(catLines(), "    private static String hintFor(int code, String endpoint, String detail) {");
        assertTrue(b.contains("if (code == 401 || code == 403) {"));
        assertTrue(b.contains("密钥无效或没权限"));
        assertTrue(b.contains("if (code == -1) {"));
        assertTrue(b.contains("这个地址返回的是网页、不是接口数据。"));
        assertTrue(b.contains("if (code == 404) {"));
        assertTrue(b.contains("多数服务商要带 /v1"));
        assertTrue(b.contains("if (code == 429) {"));
        assertTrue(b.contains("HTTP 429：被限流"));
        assertTrue(b.contains("if (code == 0) {"));
        assertTrue(b.contains("连不上服务器"));
        assertTrue(b.contains("return \"HTTP \" + code + \" \" + detail;"));
    }

    @Test
    public void catalogReusesAiClientHelpersAndHasNoState() {
        String all = String.join("\n", catLines());
        assertTrue(all.contains("AiClient.isBlank("));
        assertTrue(all.contains("AiClient.readAll("));
        assertTrue(all.contains("AiClient.safeSnippet("));
        assertTrue(all.contains("AiClient.endpointFor("));
        assertFalse("must not duplicate helpers", all.contains("private static boolean isBlank("));
        assertFalse(all.contains("private final "));
        assertTrue(all.contains("private AiModelCatalog() { }"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, CAT_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}