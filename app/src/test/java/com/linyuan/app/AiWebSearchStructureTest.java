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
 * 锁住第 333 轮把联网搜索整块从 AiClient 搬进 ai/AiWebSearch：密钥池（含冷却轮询）、限速器、searchWeb
 * 三级降级（自定义 API → websearch 号池 → Bing RSS）、websearch 请求/结果映射、Bing RSS 与 freshness 归一。
 *
 * <p>契约：池子非空或配了 websearch Key 就走号池，失败记「bing(fallback): 原因」；结果来源写进
 * LAST_SEARCH_SOURCE（pool(x/y 可用) / custom / websearch / bing）；count 默认 8、freshness 调用方优先；
 * 限速器只在池子为空时按最小间隔与每分钟上限等待，stopFlag 置位立即返回 null。
 */
public class AiWebSearchStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SEARCH_REL = "src/main/java/com/linyuan/app/ai/AiWebSearch.java";

    private static final String[] CLUSTER = {
            "    public static final class PoolKey {",
            "    public static void refreshSearchPool(AppSettings settings) {",
            "    private static int appendUserSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys, String userRaw) {",
            "    private static int appendBuiltinSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys) {",
            "    private static void logSearchPoolSources(int userCount, int added, int total) {",
            "    private static String defaultSearchBase(String configured) {",
            "    private static void loadSearchPoolEntries(String raw, final String defBase) {",
            "    private static PoolKey nextPoolKey() {",
            "    public static int poolReadyCount() {",
            "    public static <T> T withSearchLimit(java.util.function.Supplier<T> task,",
            "    public static JSONArray searchWebPublic(AppSettings settings, String query) throws Exception {",
            "    public static JSONArray searchWebPublic(AppSettings settings, String query, String freshness) throws Exception {",
            "    private static JSONArray searchWeb(AppSettings settings, String query, String freshness) throws Exception {",
            "    private static JSONArray searchViaWebsearch(AppSettings settings, String query, String freshness) throws Exception {",
            "    private static SearchTarget pickSearchTarget(AppSettings settings) {",
            "    private static JSONObject buildSearchBody(AppSettings settings, String query, String freshness) throws Exception {",
            "    private static void postSearchBody(HttpURLConnection connection, AppSettings settings, String key,",
            "    private static JSONArray parseSearchResults(String responseText) throws Exception {",
            "    private static final class SearchTarget {",
            "    private static JSONArray searchViaBingRss(AppSettings settings, String query) throws Exception {",
            "    private static JSONArray searchViaApi(AppSettings settings, String query) throws Exception {",
            "    private static JSONArray parseBingRss(String xml, int max) {",
            "    private static String firstNonBlank(String... candidates) {",
            "    public static String normalizeFreshness(String fresh) {",
    };

    private static List<String> cacheAi;

    private static List<String> cacheSearch;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> searchLines() {
        if (cacheSearch == null) cacheSearch = readLines(SEARCH_REL);
        return cacheSearch;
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
        String first = lines.get(decl);
        if (first.contains("{") && first.contains("}")) return first;
        int open = decl;
        while (open < lines.size() && !lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void aiClientKeepsSixThinDelegates() {
        List<String> a = aiLines();
        assertEquals("AiWebSearch.refreshSearchPool(settings);", body(a, "    public static void refreshSearchPool(AppSettings settings) {").trim());
        assertTrue(a.contains("    public static int searchPoolSize() { return AiWebSearch.searchPoolSize(); }"));
        assertTrue(a.contains("    public static int poolReadyCount() { return AiWebSearch.poolReadyCount(); }"));
        assertEquals("return AiWebSearch.withSearchLimit(task, stopFlag);", body(a, "    public static <T> T withSearchLimit(java.util.function.Supplier<T> task,").trim());
        assertEquals("return AiWebSearch.searchWebPublic(settings, query);", body(a, "    public static JSONArray searchWebPublic(AppSettings settings, String query) throws Exception {").trim());
        assertEquals("return AiWebSearch.searchWebPublic(settings, query, freshness);", body(a, "    public static JSONArray searchWebPublic(AppSettings settings, String query, String freshness) throws Exception {").trim());
        String all = String.join("\n", a);
        assertFalse("pool internals must have moved", all.contains("private static PoolKey nextPoolKey("));
        assertFalse(all.contains("class SearchTarget"));
        assertFalse(all.contains("/v1/search"));
        assertFalse(all.contains("format=rss"));
        assertTrue("source marker now lives in AiWebSearch", all.contains("AiWebSearch.LAST_SEARCH_SOURCE"));
    }

    @Test
    public void aiClientWidensOnlyChatKey() {
        String all = String.join("\n", aiLines());
        assertTrue(all.contains("    static String chatKey(AppSettings s) { return pick(s.chatApiKey, s.apiKey); }"));
    }

    @Test
    public void clusterKeepsDeclarationOrder() {
        List<String> s = searchLines();
        int prev = -1;
        for (String sig : CLUSTER) {
            int p = at(s, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", s).contains("public final class AiWebSearch {"));
    }

    @Test
    public void poolRefreshKeepsDedupeAndCooldown() {
        String b = body(searchLines(), "    public static void refreshSearchPool(AppSettings settings) {");
        assertTrue(b.contains("searchPool.clear();"));
        assertTrue(b.contains("poolCooldownMs = Math.max(0, settings.searchPoolCooldownSec) * 1000L;"));
        assertTrue(b.contains("if (raw.trim().isEmpty()) return;"));
        assertTrue(b.contains("loadSearchPoolEntries(raw, defaultSearchBase(settings.searchBaseUrl));"));
        String load = body(searchLines(), "    private static void loadSearchPoolEntries(String raw, final String defBase) {");
        assertTrue(load.contains("if (!key.isEmpty()) searchPool.add(new PoolKey(base, key));"));
        assertTrue(load.contains("android.util.Log.i(\"VC_SEARCH\", AiWebSearchText.poolLoaded(searchPool.size(), poolCooldownMs / 1000));"));
    }

    @Test
    public void searchLadderPrefersCustomThenPoolThenBing() {
        String b = body(searchLines(), "    private static JSONArray searchWeb(AppSettings settings, String query, String freshness) throws Exception {");
        assertTrue(b.contains("if (!AiClient.isBlank(settings.webSearchApiUrl)) {"));
        assertTrue(b.contains("LAST_SEARCH_SOURCE = \"custom\";"));
        assertTrue(b.contains("if (!AiClient.isBlank(settings.searchApiKey) || searchPoolSize() > 0) {"));
        assertTrue(b.contains("LAST_SEARCH_SOURCE = \"websearch\";"));
        assertTrue(b.contains("LAST_SEARCH_SOURCE = \"bing(fallback): \" + e.getMessage();"));
        assertTrue(b.contains("return searchViaBingRss(settings, query);"));
    }

    @Test
    public void websearchKeepsCountFreshnessAndSixDates() {
        String body = body(searchLines(), "    private static JSONObject buildSearchBody(AppSettings settings, String query, String freshness) throws Exception {");
        assertTrue(body.contains("body.put(\"count\", settings.searchCount > 0 ? settings.searchCount : 8);"));
        assertTrue(body.contains("!AiClient.isBlank(freshness) ? freshness.trim()"));
        assertTrue(body.contains("body.put(\"freshness\", fresh);"));
        String parse = body(searchLines(), "    private static JSONArray parseSearchResults(String responseText) throws Exception {");
        for (String field : new String[]{"date", "datePublished", "published_at", "publishedTime",
                "publish_date", "dateLastCrawled"}) {
            assertTrue("must read " + field, parse.contains("r.optString(\"" + field + "\", \"\")"));
        }
        assertTrue(parse.contains("if (out.length() == 0) throw new RuntimeException(AiWebSearchText.noResults());"));
    }

    @Test
    public void limiterOnlyPacesWhenPoolIsEmpty() {
        String b = body(searchLines(), "    public static <T> T withSearchLimit(java.util.function.Supplier<T> task,");
        assertTrue(b.contains("boolean poolActive = !searchPool.isEmpty();"));
        assertTrue(b.contains("if (!poolActive && !gapDisabled) {"));
        assertTrue(b.contains("if (!poolActive && !minuteDisabled) {"));
        assertTrue(b.contains("if (stopFlag != null && stopFlag.get()) return null;"));
        assertTrue(b.contains("return task.get();"));
    }

    @Test
    public void stateTravelsWithThePoolAndHelpersStayInAiClient() {
        String all = String.join("\n", searchLines());
        assertTrue(all.contains("private static final java.util.List<PoolKey> searchPool"));
        assertTrue(all.contains("public static volatile long poolCooldownMs = 10000;"));
        assertTrue(all.contains("public static volatile String LAST_SEARCH_SOURCE = \"\";"));
        assertTrue(all.contains("AiClient.isBlank("));
        assertTrue(all.contains("AiClient.readAll("));
        assertTrue(all.contains("AiClient.safeSnippet("));
        assertTrue(all.contains("AiClient.safeOptString("));
        assertTrue(all.contains("AiClient.chatKey("));
        assertTrue(all.contains("AiClient.maskKey("));
        assertFalse("must not duplicate helpers", all.contains("static boolean isBlank("));
        assertFalse(all.contains("private static String chatKey("));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, SEARCH_REL}) {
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