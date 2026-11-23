package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 ui/BrowserPanel 的 WebView 回调接线（第 166 轮把 createWebViewClient 里 4 个回调体搬成
 * isAllowedNavigation / handlePageStarted / handleReceivedError / handlePageFinished）。
 *
 * <p>这几个回调是「面板里点一个链接」的全部行为：放行规则错了会把面板带走（intent:// 之类），
 * 报错路径不叫醒 NavWaiter 会让「打开这个网页」一直转圈，加载完成忘了 startLoginDetect 就再也弹不出登录预填条。
 * 都是真机才看得见的差异，所以这里钉的是**委托关系、放行规则与两条路径里的顺序**。
 */
public class BrowserPanelWebViewClientStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/BrowserPanel.java";
    private static final String SIG = "    private WebViewClient createWebViewClient() {";

    private static final String[] HELPER_SIGS = {
        "    private boolean isAllowedNavigation(WebResourceRequest req) {",
        "    private void handlePageStarted(String url) {",
        "    private void handleReceivedError(WebResourceRequest req, android.webkit.WebResourceError err) {",
        "    private void handlePageFinished(WebView v, String url) {",
    };

    private static final String[][] REQUIRED = {
        {
            "String u = (req == null || req.getUrl() == null) ? \"\" : req.getUrl().toString();",
            "if (!u.isEmpty() && !u.startsWith(\"http://\") && !u.startsWith(\"https://\")) {",
            "dlog(\"block non-http scheme: \"",
            "return true;",
            "return false;",
        },
        {
            "if (progress != null) {",
            "progress.setVisibility(View.VISIBLE);",
            "progress.setProgress(5);",
            "pageLoading = true;",
            "hideLoginBar();",
            "ui.post(() -> {",
            "statusText.setText(BrowserText.loading(url));",
        },
        {
            "if (req != null && req.isForMainFrame()) {",
            "final String d = err == null ? \"\" : String.valueOf(err.getDescription());",
            "pageLoading = false;",
            "NavWaiter w = navWaiter;",
            "w.onDone(req.getUrl() == null ? \"\" : req.getUrl().toString(),",
            "BrowserText.pageError(d));",
            "statusText.setText(BrowserText.pageErrorStatus(d));",
        },
        {
            "NavWaiter w = navWaiter;",
            "if (w != null) w.onDone(url, \"\");",
            "dlog(\"onPageFinished url=\" + url",
            "if (progress != null) progress.setVisibility(View.GONE);",
            "pageLoading = false;",
            "web.requestLayout();",
            "web.invalidate();",
            "lastUrl = url == null ? \"\" : url;",
            "String t = v.getTitle();",
            "lastTitle = t == null ? \"\" : t;",
            "startLoginDetect();",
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
        fail("BrowserPanel.java not found from " + new File("").getAbsolutePath());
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

    private static List<String> body(List<String> lines, String sig, int sigExtra) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) return lines.subList(i + 1 + sigExtra, j);
        }
        throw new AssertionError("unterminated method: " + sig);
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

    @Test
    public void factoryIsShortAndDelegatesInOrder() {
        List<String> b = body(sourceLines(), SIG, 0);
        assertTrue("createWebViewClient must stay small (was 85 lines): " + b.size(), b.size() <= 30);
        String[] order = {
            "return isAllowedNavigation(req);",
            "handlePageStarted(url);",
            "handleReceivedError(req, err);",
            "handlePageFinished(v, url);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("delegate missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyCallbackDelegatesExactlyOnce() {
        List<String> lines = sourceLines();
        List<String> factory = body(lines, SIG, 0);
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("delegate count for " + name, 1, occurrences(factory, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInCallbackOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("createWebViewClient not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after the factory: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i], 0);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helperBody, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void onlyHttpAndHttpsAreAllowed() {
        List<String> b = body(sourceLines(), HELPER_SIGS[0], 0);
        assertTrue("空 url 必须放行（首页 / about:blank）",
                indexOfFrom(b, "!u.isEmpty() && !u.startsWith(\"http://\") && !u.startsWith(\"https://\")", 0) >= 0);
        int block = indexOfFrom(b, "return true;", 0);
        int allow = indexOfFrom(b, "return false;", 0);
        assertTrue("拦掉时要 return true（WebView 就不再自己跳）", block >= 0);
        assertTrue("放行要 return false", allow > block);
    }

    @Test
    public void errorPathWakesTheWaiterThenShowsTheReason() {
        List<String> b = body(sourceLines(), HELPER_SIGS[2], 0);
        String[] order = {
            "if (req != null && req.isForMainFrame()) {",
            "pageLoading = false;",
            "if (w != null) w.onDone(",
            "BrowserText.pageError(d));",
            "statusText.setText(BrowserText.pageErrorStatus(d));",
            "statusText.setVisibility(View.VISIBLE);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("error path broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void finishedPathUpdatesStateThenDetectsLoginLast() {
        List<String> b = body(sourceLines(), HELPER_SIGS[3], 0);
        int finish = indexOfFrom(b, "if (w != null) w.onDone(url, \"\");", 0);
        int progress = indexOfFrom(b, "progress.setVisibility(View.GONE);", 0);
        int url = indexOfFrom(b, "lastUrl = url == null ? \"\" : url;", 0);
        int title = indexOfFrom(b, "lastTitle = t == null ? \"\" : t;", 0);
        int hide = indexOfFrom(b, "if (statusText != null) statusText.setVisibility(View.GONE);", 0);
        int login = indexOfFrom(b, "startLoginDetect();", 0);
        assertTrue("NavWaiter 必须先被叫醒", finish >= 0);
        assertTrue("进度条要在记状态之前收", progress > finish);
        assertTrue("先记 url 再记标题", url > progress && title > url);
        assertTrue("最后收起状态栏", hide > title);
        assertTrue("startLoginDetect 必须是最后一步（它会阻塞等回调）", login > hide);
    }

    @Test
    public void noBareBlockScope() {
        List<String> body = body(sourceLines(), SIG, 0);
        for (String l : body) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("createWebViewClient");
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
        int sigLine = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") || t.startsWith("public ")) {
                if (t.contains(" " + name + "(")) sigLine = i;
            }
        }
        assertTrue("method not found: " + name, sigLine >= 0);
        int open = sigLine;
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
