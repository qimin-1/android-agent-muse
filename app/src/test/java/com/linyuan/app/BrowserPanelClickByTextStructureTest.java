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
 * 锁住第 247 轮对 BrowserPanel.clickByText 的拆分：原来 70 行里 35 行是内联 JS（找可见可点元素并打分），
 * 中段夹两条失败文案与整段跳转兜底，现在三者各自成方法，主方法只跑一次 evalSync 并分派。
 *
 * <p>按文本点按是浏览器代理写操作的主入口：只有可见元素参与、完全匹配优先于包含、同档优先链接/按钮、
 * 再取更短文案；没跳转且 href 是外链就直接打开一次。任何一处打分或兜底走动都会让模型点错元素。
 */
public class BrowserPanelClickByTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/BrowserPanel.java";

    private static final String SIG = "    public String clickByText(String text) {";

    private static final String SIG_JS = "    private static String clickByTextJs(String text) {";

    private static final String SIG_FAIL = "    private static String clickFailureText(org.json.JSONObject o, String text) {";

    private static final String SIG_NAV = "    private String postClickNavigation(String beforeUrl, String href) {";

    private static final String[] MAIN = {
            "if (web == null || TextUtils.isEmpty(text)) return null;",
            "paceGate();",
            "final String beforeUrl = lastUrl == null ? \"\" : lastUrl;",
            "final String js = clickByTextJs(text);",
            "String raw = evalSync(js, 5000);",
            "if (raw == null) return null;",
            "try {",
            "org.json.JSONObject o = new org.json.JSONObject(raw);",
            "if (!o.optBoolean(\"ok\")) return clickFailureText(o, text);",
            "String href = o.optString(\"href\", \"\");",
            "String hit = o.optString(\"hit\", text);",
            "String nav = postClickNavigation(beforeUrl, href);",
            "return \"Clicked \\\"\" + hit + \"\\\"\" + (href.isEmpty() ? \" (in-page element)\" : \" -> \" + href) + \". \" + nav;",
            "} catch (Throwable t) {",
            "return null;",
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
        fail("BrowserPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyEvalsOnceAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("clickByText must stay small (was 70 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsJsOrFallbacks() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build JS", all.contains("querySelectorAll"));
        assertFalse("main must not await navigation", all.contains("waitNav("));
        assertFalse("main must not open hrefs directly", all.contains("loadUrl("));
        assertFalse("main must not know the failure copy", all.contains("No clickable"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_JS, SIG_FAIL, SIG_NAV}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void jsKeepsCandidateScanAndScoring() {
        String b = bodyText(SIG_JS);
        assertTrue(b.contains("var all=document.querySelectorAll('a,button,input[type=submit],input[type=button],"));
        assertTrue(b.contains("if(!visible(el))continue;"));
        assertTrue(b.contains("var t=(el.innerText||el.value||el.getAttribute('aria-label')||el.title||'').trim();"));
        assertTrue(b.contains("function hit(c){return c.lt===want?0:(c.lt.indexOf(want)>=0?1:-1);}"));
        assertTrue(b.contains("function isLink(c){var n=c.el.tagName;return n==='A'||n==='BUTTON'"));
        assertTrue(b.contains("if(cl&&!bl)better=true;"));
        assertTrue(b.contains("else if(cl===bl&&cands[i].t.length<best.t.length)better=true;"));
        assertTrue(b.contains("if(bi<0)return JSON.stringify({ok:false,n:cands.length});"));
        assertTrue(b.contains("el.scrollIntoView({block:'center'});"));
        assertTrue(b.contains("el.click();"));
        assertTrue(b.contains("href:(el.href||'').toString().slice(0,300),total:cands.length});"));
    }

    @Test
    public void failureTextKeepsTwoReasons() {
        String b = bodyText(SIG_FAIL);
        assertTrue(b.contains("if (o.has(\"err\")) return \"Click failed: \" + o.optString(\"err\");"));
        assertTrue(b.contains("return \"No clickable \\\"\" + text + \"\\\" found on the page (the page has \" + o.optInt(\"n\")"));
        assertTrue(b.contains("+ \" clickable elements). Use browser_read to see what is actually on the page.\";"));
    }

    @Test
    public void navigationHelperKeepsDirectOpenFallback() {
        String b = bodyText(SIG_NAV);
        assertTrue(b.contains("String nav = waitNav(beforeUrl, 2500);"));
        assertTrue(b.contains("String urlNow = lastUrl == null ? \"\" : lastUrl;"));
        assertTrue(b.contains("if (urlNow.equals(beforeUrl) && !pageLoading"));
        assertTrue(b.contains("&& href.startsWith(\"http\") && !href.equals(beforeUrl)) {"));
        assertTrue(b.contains("loadUrl(href);"));
        assertTrue(b.contains("String nav2 = waitNav(beforeUrl, 4000);"));
        assertTrue(b.contains("nav = \"The click did not trigger navigation, so its target URL was opened directly. \" + nav2;"));
        assertTrue(b.contains("nav = \"Neither the click nor opening the URL directly caused navigation (the link may require login or open in-site via JS). \""));
        assertTrue(b.contains("return nav;"));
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
        fail("BrowserPanel.java not found");
    }
}