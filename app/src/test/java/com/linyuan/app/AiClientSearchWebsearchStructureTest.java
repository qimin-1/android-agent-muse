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
 * 锁住第 209 轮对 AiClient.searchViaWebsearch 的拆分：原来 65 行里连做「选出口（号池/设置）→ 拼 URL →
 * 拼请求体 → POST 写 JSON → 判 4xx → 映射结果（六种日期字段）」，现在主方法只做四次调用与三条分支。
 *
 * <p>搜索是联网能力的入口：号池可用时来源标记必须写「pool(x/y 可用)」、池空时回落设置并去尾斜杠、
 * count 默认 8、freshness 调用方优先、结果日期要兼容六种上游字段名。任何一处变动都会让搜索静默换源。
 */
public class AiClientSearchWebsearchStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiWebSearch.java";

    private static final String SIG =
            "    private static JSONArray searchViaWebsearch(AppSettings settings, String query, String freshness) throws Exception {";

    private static final String SIG_TARGET = "    private static SearchTarget pickSearchTarget(AppSettings settings) {";

    private static final String SIG_BODY =
            "    private static JSONObject buildSearchBody(AppSettings settings, String query, String freshness) throws Exception {";

    private static final String SIG_POST =
            "    private static void postSearchBody(HttpURLConnection connection, AppSettings settings, String key,";

    private static final String SIG_PARSE = "    private static JSONArray parseSearchResults(String responseText) throws Exception {";

    private static final String[] MAIN = {
            "SearchTarget target = pickSearchTarget(settings);",
            "String endpoint = target.base + \"/v1/search\";",
            "JSONObject body = buildSearchBody(settings, query, freshness);",
            "HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();",
            "try {",
            "postSearchBody(connection, settings, target.key, body);",
            "int code = connection.getResponseCode();",
            "InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();",
            "String responseText = AiClient.readAll(input);",
            "if (code >= 400) {",
            "throw new RuntimeException(\"HTTP \" + code + \" \" + AiClient.safeSnippet(responseText));",
            "}",
            "return parseSearchResults(responseText);",
            "} finally {",
            "connection.disconnect();",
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
    public void mainOnlyCallsTheFourSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("searchViaWebsearch must stay small (was 65 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerPicksThePoolOrParsesResults() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not touch the pool", all.contains("nextPoolKey("));
        assertFalse("main must not build the request body", all.contains("body.put("));
        assertFalse("main must not map items", all.contains("firstNonBlank("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TARGET, SIG_BODY, SIG_POST, SIG_PARSE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void targetPrefersPoolThenFallsBack() {
        String b = bodyText(SIG_TARGET);
        assertTrue(b.contains("PoolKey picked = nextPoolKey();"));
        assertTrue(b.contains("base = picked.baseUrl;"));
        assertTrue(b.contains("key = picked.apiKey;"));
        assertTrue(b.contains("LAST_SEARCH_SOURCE = AiWebSearchText.poolSource(poolReadyCount(), searchPool.size());"));
        assertTrue(b.contains("base = AiClient.isBlank(settings.searchBaseUrl) ? \"\" : settings.searchBaseUrl.trim();"));
        assertTrue(b.contains("while (base.endsWith(\"/\")) base = base.substring(0, base.length() - 1);"));
        assertTrue(b.contains("return new SearchTarget(base, key);"));
    }

    @Test
    public void bodyKeepsCountDefaultAndFreshnessPriority() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("body.put(\"query\", query);"));
        assertTrue(b.contains("settings.searchCount > 0 ? settings.searchCount : 8"));
        assertTrue(b.contains("!AiClient.isBlank(freshness) ? freshness.trim()"));
        assertTrue(b.contains("settings.searchFreshness.trim()"));
        assertTrue(b.contains("if (!fresh.isEmpty()) {"));
        assertTrue(b.contains("body.put(\"freshness\", fresh);"));
    }

    @Test
    public void postKeepsTimeoutAuthAndUtf8() {
        String b = bodyText(SIG_POST);
        assertTrue(b.contains("connection.setRequestMethod(\"POST\");"));
        assertTrue(b.contains("settings.connectTimeout > 0 ? settings.connectTimeout : 20000"));
        assertTrue(b.contains("settings.readTimeout > 0 ? settings.readTimeout : 60000"));
        assertTrue(b.contains("connection.setRequestProperty(\"Content-Type\", \"application/json\");"));
        assertTrue(b.contains("connection.setRequestProperty(\"Authorization\", \"Bearer \" + (key == null ? \"\" : key.trim()));"));
        assertTrue(b.contains("output.write(body.toString().getBytes(StandardCharsets.UTF_8));"));
        assertTrue(b.contains("output.close();"));
    }

    @Test
    public void parserKeepsSixDateFieldsAndEmptyGuard() {
        String b = bodyText(SIG_PARSE);
        assertTrue(b.contains("JSONObject root = new JSONObject(responseText);"));
        assertTrue(b.contains("JSONArray results = root.optJSONArray(\"results\");"));
        for (String field : new String[]{"date", "datePublished", "published_at", "publishedTime",
                "publish_date", "dateLastCrawled"}) {
            assertTrue("must read " + field, b.contains("r.optString(\"" + field + "\", \"\")"));
        }
        assertTrue(b.contains("if (out.length() == 0) throw new RuntimeException(AiWebSearchText.noResults());"));
        assertTrue(b.contains("return out;"));
    }

    @Test
    public void targetHolderKeepsBothFields() {
        String all = String.join("\n", sourceLines());
        assertTrue(all.contains("private static final class SearchTarget"));
        assertTrue(all.contains("final String base;"));
        assertTrue(all.contains("final String key;"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    if (text.contains("\r\n")) {
                        assertEquals("no bare LF lines allowed next to CRLF",
                                text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                    } else {
                        assertFalse("AiClient.java must not mix CR into an LF file", text.contains("\r"));
                    }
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