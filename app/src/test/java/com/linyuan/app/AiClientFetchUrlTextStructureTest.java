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
 * 锁住第 208 轮对 AiClient.fetchUrlText(depth) 的拆分：原来 78 行一条方法里连做「补协议 → 配连接 →
 * 判重定向递归 → 判 4xx → 读 4MB 正文并猜编码 → 正则抽可读文本 → 兜底全文」，现在主方法只做
 * 「规范化 → 建连 → 三条分支 → 读/抽」，六段细节各成方法。
 *
 * <p>抓网页是搜索链路的地基：重定向最多 4 跳、正文最多 4MB、编码按 charset 猜且失败回退 UTF-8、
 * 没有结构化段落时退回全文、全空才报「页面没有可读文本」。任何一处阈值或顺序变动都会让搜索变哑。
 */
public class AiClientFetchUrlTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiWebFetch.java";

    private static final String SIG =
            "    private static String fetchUrlText(AppSettings settings, String url, final int depth) throws Exception {";

    private static final String SIG_NORMALIZE = "    private static String normalizeFetchUrl(String url) {";

    private static final String SIG_CONFIGURE =
            "    private static void configureFetchConnection(HttpURLConnection connection, AppSettings settings) throws Exception {";

    private static final String SIG_REDIRECT = "    private static boolean isRedirectCode(int code) {";

    private static final String SIG_RESOLVE =
            "    private static String resolveRedirectTarget(String target, String loc) throws Exception {";

    private static final String SIG_BODY =
            "    private static String readFetchBody(HttpURLConnection connection) throws Exception {";

    private static final String SIG_EXTRACT = "    private static String extractReadableText(String html) {";

    private static final String[] MAIN = {
            "String target = normalizeFetchUrl(url);",
            "HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();",
            "try {",
            "configureFetchConnection(connection, settings);",
            "int code = connection.getResponseCode();",
            "if (isRedirectCode(code) && depth < 4) {",
            "String loc = connection.getHeaderField(\"Location\");",
            "if (loc != null && !loc.isEmpty()) {",
            "connection.disconnect();",
            "String next = resolveRedirectTarget(target, loc);",
            "return fetchUrlText(settings, next, depth + 1);",
            "}",
            "}",
            "if (code >= 400) {",
            "InputStream err = connection.getErrorStream();",
            "throw new RuntimeException(\"HTTP \" + code + \" \" + (err == null ? \"\" : AiClient.safeSnippet(AiClient.readAll(err))));",
            "}",
            "String html = readFetchBody(connection);",
            "return extractReadableText(html);",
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
    public void mainKeepsOnlyTheFetchLadder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("fetchUrlText must stay small (was 78 lines): " + b.size(), b.size() <= 26);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerParsesTheBody() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not read the stream", all.contains("buffer.write("));
        assertFalse("main must not regex the html", all.contains("Pattern.compile("));
        assertFalse("main must not set headers", all.contains("setRequestProperty("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_NORMALIZE, SIG_CONFIGURE, SIG_REDIRECT, SIG_RESOLVE,
                SIG_BODY, SIG_EXTRACT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void normalizeKeepsBlankCheckAndScheme() {
        String b = bodyText(SIG_NORMALIZE);
        assertTrue(b.contains("if (AiClient.isBlank(url)) throw new RuntimeException(\"url 不能为空\");"));
        assertTrue(b.contains("String target = url.trim();"));
        assertTrue(b.contains("if (!target.startsWith(\"http://\") && !target.startsWith(\"https://\")) {"));
        assertTrue(b.contains("target = \"https://\" + target;"));
        assertTrue(b.contains("return target;"));
    }

    @Test
    public void connectionKeepsTimeoutsAndHeaders() {
        String b = bodyText(SIG_CONFIGURE);
        assertTrue(b.contains("connection.setRequestMethod(\"GET\");"));
        assertTrue(b.contains("settings.connectTimeout > 0 ? settings.connectTimeout : 20000"));
        assertTrue(b.contains("settings.readTimeout > 0 ? settings.readTimeout : 30000"));
        assertTrue(b.contains("connection.setInstanceFollowRedirects(true);"));
        assertTrue(b.contains("Chrome/120.0 Safari/537.36"));
        assertTrue(b.contains("connection.setRequestProperty(\"Accept-Language\", \"zh-CN,zh;q=0.9\");"));
    }

    @Test
    public void redirectCodesAreExactlyTheFive() {
        String b = bodyText(SIG_REDIRECT);
        assertTrue(b.contains("HttpURLConnection.HTTP_MOVED_PERM"));
        assertTrue(b.contains("HttpURLConnection.HTTP_MOVED_TEMP"));
        assertTrue(b.contains("HttpURLConnection.HTTP_SEE_OTHER"));
        assertTrue(b.contains("code == 307"));
        assertTrue(b.contains("code == 308"));
        assertTrue(b.contains("return code == HttpURLConnection.HTTP_MOVED_PERM"));
    }

    @Test
    public void resolveKeepsAbsoluteVersusRelative() {
        String b = bodyText(SIG_RESOLVE);
        assertTrue(b.contains("return loc.startsWith(\"http\") ? loc"));
        assertTrue(b.contains(": new java.net.URL(new java.net.URL(target), loc).toString();"));
    }

    @Test
    public void bodyKeepsCapAndCharsetFallback() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("byte[] raw = new byte[1024 * 1024];"));
        assertTrue(b.contains("total < 4 * 1024 * 1024"));
        assertTrue(b.contains("String charset = \"UTF-8\";"));
        assertTrue(b.contains("contentType.toLowerCase().indexOf(\"charset=\")"));
        assertTrue(b.contains("cs.length() < 32"));
        assertTrue(b.contains("return new String(buffer.toByteArray(), charset);"));
        assertTrue(b.contains("return new String(buffer.toByteArray(), StandardCharsets.UTF_8);"));
    }

    @Test
    public void extractorKeepsStructuredThenPlainThenThrow() {
        String b = bodyText(SIG_EXTRACT);
        assertTrue(b.contains("(h[1-3]|p|li|blockquote)[^>]*>(.*?)</\\\\1>"));
        assertTrue(b.contains("if (piece.length() < 2) continue;"));
        assertTrue(b.contains("text.append(\"【\").append(piece).append(\"】\\n\")"));
        assertTrue(b.contains("if (text.length() > FETCH_ONCE_CHARS * 4) break;"));
        assertTrue(b.contains("String plain = AiClient.stripXmlTags(html);"));
        assertTrue(b.contains("plain.substring(0, FETCH_ONCE_CHARS * 4)"));
        assertTrue(b.contains("if (result.isEmpty()) throw new RuntimeException(\"页面没有可读文本\");"));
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
                    assertTrue(text.contains("\n"));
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