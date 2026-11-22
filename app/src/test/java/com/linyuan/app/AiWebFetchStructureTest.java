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
 * 锁住第 332 轮把抓网页整条链从 AiClient 搬进 ai/AiWebFetch：取字符窗口、websearch 优先、自解析降级、
 * 重定向、4MB 正文与编码猜测、可读文本抽取。
 *
 * <p>契约：websearch 有 Key 先走远端抓取，失败记「self(fallback): 原因」后降级；自解析最多 4 跳重定向；
 * 正文按 Content-Type 猜编码且失败回落 UTF-8；没有结构化段落退回全文，全空才报「页面没有可读文本」。
 * AiClient 只留两条公开转调，抓取来源标记跟着链路走。
 */
public class AiWebFetchStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String FETCH_REL = "src/main/java/com/linyuan/app/ai/AiWebFetch.java";

    private static final String[] CLUSTER = {
            "    public static final int FETCH_ONCE_CHARS = 6000;",
            "    public static final int FETCH_MAX_CHARS = 20000;",
            "    public static volatile String LAST_FETCH_SOURCE = \"\";",
            "    private AiWebFetch() { }",
            "    public static String fetchUrlText(AppSettings settings, String url) throws Exception {",
            "    public static String fetchUrlText(AppSettings settings, String url, int offset, int maxChars) throws Exception {",
            "    private static String fetchUrlRaw(AppSettings settings, String url) throws Exception {",
            "    private static String fetchViaWebsearch(AppSettings settings, String url) throws Exception {",
            "    private static String fetchUrlText(AppSettings settings, String url, final int depth) throws Exception {",
            "    private static String normalizeFetchUrl(String url) {",
            "    private static void configureFetchConnection(HttpURLConnection connection, AppSettings settings) throws Exception {",
            "    private static boolean isRedirectCode(int code) {",
            "    private static String resolveRedirectTarget(String target, String loc) throws Exception {",
            "    private static String readFetchBody(HttpURLConnection connection) throws Exception {",
            "    private static String extractReadableText(String html) {",
    };

    private static List<String> cacheAi;

    private static List<String> cacheFetch;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> fetchLines() {
        if (cacheFetch == null) cacheFetch = readLines(FETCH_REL);
        return cacheFetch;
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
    public void aiClientKeepsOnlyTwoDelegates() {
        List<String> a = aiLines();
        assertEquals("return AiWebFetch.fetchUrlText(settings, url);",
                body(a, "    public static String fetchUrlText(AppSettings settings, String url) throws Exception {").trim());
        assertEquals("return AiWebFetch.fetchUrlText(settings, url, offset, maxChars);",
                body(a, "    public static String fetchUrlText(AppSettings settings, String url, int offset, int maxChars) throws Exception {").trim());
        String all = String.join("\n", a);
        assertFalse("fetch internals must have moved", all.contains("private static String readFetchBody("));
        assertFalse(all.contains("private static String normalizeFetchUrl("));
        assertFalse("fetch constants must have moved", all.contains("FETCH_ONCE_CHARS"));
        assertFalse(all.contains("/v1/webfetch"));
        assertTrue("UI marker now lives in AiWebFetch", all.contains("AiWebFetch.LAST_FETCH_SOURCE"));
    }

    @Test
    public void aiClientWidensOnlyStripXmlTags() {
        String all = String.join("\n", aiLines());
        assertTrue(all.contains("    static String stripXmlTags(String text) {"));
        assertTrue(all.contains("return RssFeed.stripTags(text);"));
    }

    @Test
    public void fetchKeepsClusterInOrder() {
        List<String> f = fetchLines();
        int prev = -1;
        for (String sig : CLUSTER) {
            int p = at(f, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", f).contains("public final class AiWebFetch {"));
    }

    @Test
    public void windowKeepsCapsAndOffsetContract() {
        String b = body(fetchLines(), "    public static String fetchUrlText(AppSettings settings, String url, int offset, int maxChars) throws Exception {");
        assertTrue(b.contains("String full = fetchUrlRaw(settings, url);"));
        assertTrue(b.contains("int once = maxChars > 0 ? Math.min(FETCH_MAX_CHARS, maxChars) : FETCH_ONCE_CHARS;"));
        assertTrue(b.contains("if (offset >= total) {"));
        assertTrue(b.contains("\" is past the end of the text (\" + total + \" characters in total); there is nothing to return.\""));
        assertTrue(b.contains("sb.append(\"[Fetched characters \").append(start + 1).append(\"~\").append(end).append(\" of \")"));
        assertTrue(b.contains("append(\"with the same url and offset=\")"));
        assertTrue(b.contains("sb.append(\"\\n\\n(End of text reached.)\");"));
    }

    @Test
    public void rawPrefersWebsearchThenFallsBackWithReason() {
        String b = body(fetchLines(), "    private static String fetchUrlRaw(AppSettings settings, String url) throws Exception {");
        assertTrue(b.contains("if (settings != null && !AiClient.isBlank(settings.searchApiKey)) {"));
        assertTrue(b.contains("String t = fetchViaWebsearch(settings, url);"));
        assertTrue(b.contains("LAST_FETCH_SOURCE = \"websearch\";"));
        assertTrue(b.contains("LAST_FETCH_SOURCE = \"self(fallback): \" + e.getMessage();"));
        assertTrue(b.contains("LAST_FETCH_SOURCE = \"self\";"));
        assertTrue(b.contains("return fetchUrlText(settings, url, 0);"));
    }

    @Test
    public void websearchKeepsEndpointBearerAndTitleHeader() {
        String b = body(fetchLines(), "    private static String fetchViaWebsearch(AppSettings settings, String url) throws Exception {");
        assertTrue(b.contains("if (AiClient.isBlank(url)) throw new RuntimeException(\"url 不能为空\");"));
        assertTrue(b.contains("isBlank(settings.searchBaseUrl) ? \"\""));
        assertTrue(b.contains("new URL(base + \"/v1/webfetch\").openConnection();"));
        assertTrue(b.contains("connection.setRequestProperty(\"Authorization\", \"Bearer \" + settings.searchApiKey.trim());"));
        assertTrue(b.contains("if (content.isEmpty()) throw new RuntimeException(\"抓取无正文\");"));
        assertTrue(b.contains("String header = title.isEmpty() ? \"\" : \"【\" + title + \"】\\n\";"));
    }

    @Test
    public void redirectsStopAtFourHops() {
        String b = body(fetchLines(), "    private static String fetchUrlText(AppSettings settings, String url, final int depth) throws Exception {");
        assertTrue(b.contains("String target = normalizeFetchUrl(url);"));
        assertTrue(b.contains("if (isRedirectCode(code) && depth < 4) {"));
        assertTrue(b.contains("String next = resolveRedirectTarget(target, loc);"));
        assertTrue(b.contains("return fetchUrlText(settings, next, depth + 1);"));
        assertTrue(b.contains("String html = readFetchBody(connection);"));
        assertTrue(b.contains("return extractReadableText(html);"));
    }

    @Test
    public void fetchHasNoStateApartFromTheMarker() {
        String all = String.join("\n", fetchLines());
        assertTrue(all.contains("private AiWebFetch() { }"));
        assertFalse(all.contains("private final "));
        assertTrue(all.contains("AiClient.isBlank("));
        assertTrue(all.contains("AiClient.readAll("));
        assertTrue(all.contains("AiClient.safeSnippet("));
        assertTrue(all.contains("AiClient.stripXmlTags("));
        assertFalse("must not duplicate helpers", all.contains("static boolean isBlank("));
        assertFalse(all.contains("private static String stripXmlTags("));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, FETCH_REL}) {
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