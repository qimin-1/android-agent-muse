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
 * 锁住第 267 轮对 BrowserPanel 两处长方法的拆分：
 * <ul>
 *   <li>{@code addOverlayViews} 62 行 → 进度条 / 状态文字 / 小岛 / 返回键 / 登录预填条各一个方法；</li>
 *   <li>{@code fillSavedLogin} 59 行 → 查账号 / 注入脚本 / 判回包 / 记使用各一个方法。</li>
 * </ul>
 *
 * <p>五个浮层是浏览器页面上的全部控件，层级顺序（进度 → 状态 → 小岛 → 返回 → 预填条）决定谁能点到；
 * 预填脚本是唯一会把密码写进页面的地方，必须只找可见密码框、用原生 setter 派发 input/change、
 * 且**永不自动提交**；回包不是 ok 时要给出「可能还没加载完」的提示而不是静默。
 */
public class BrowserPanelOverlayAndLoginStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/BrowserPanel.java";

    /** r630 起登录记忆（检测/预填/忘记/JS 桥）搬到 BrowserLoginFlow。 */
    private static final String REL_FLOW = "src/main/java/com/linyuan/app/ui/BrowserLoginFlow.java";

    private static final String SIG_OVERLAY = "    private void addOverlayViews() {";

    private static final String SIG_FILL = "    private void fillSavedLogin(String host) {";

    private static final String[] OVERLAY_HELPERS = {
            "    private void addProgressBar() {",
            "    private void addStatusText() {",
            "    private void addIsland() {",
            "    private void addBackButton() {",
            "    private void addLoginBar() {",
    };

    private static final String[] FILL_HELPERS = {
            "    private AppDatabase.WebLogin lookupSavedLogin(String host) {",
            "    private String buildLoginFillJs(String ju, String jp) {",
            "    private static boolean loginFillSucceeded(String raw) {",
            "    private void markLoginUsed(String host) {",
    };

    private static final String[] OVERLAY_MAIN = {
            "addProgressBar();",
            "addStatusText();",
            "addIsland();",
            "addBackButton();",
            "addLoginBar();",
    };

    private static final String[] FILL_MAIN = {
            "AppDatabase.WebLogin w = lookupSavedLogin(host);",
            "if (w == null || w.password == null || w.password.isEmpty()) {",
            "hideLoginBar();",
            "return;",
            "}",
            "final String ju = w.username == null ? \"\" : w.username;",
            "final String jp = w.password;",
            "String raw = this.host.evalSync(buildLoginFillJs(ju, jp), 5000);",
            "if (!loginFillSucceeded(raw)) {",
            "ui().post(() -> Toast.makeText(ctx(),",
            "BrowserText.loginFormNotFound(),",
            "Toast.LENGTH_SHORT).show());",
            "return;",
            "}",
            "markLoginUsed(host);",
            "hideLoginBar();",
            "ui().post(() -> Toast.makeText(ctx(), BrowserText.loginFilled(),",
            "Toast.LENGTH_SHORT).show());",
            "this.host.dlog(BrowserText.loginFilledLog(host));",
    };

    private static List<String> cache;

    private static List<String> flowCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readFrom(REL, "BrowserPanel.java");
    }

    private static synchronized List<String> flowLines() {
        if (flowCache != null) return flowCache;
        return flowCache = readFrom(REL_FLOW, "BrowserLoginFlow.java");
    }

    private static List<String> readFrom(String rel, String name) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(name + " not found from " + new File("").getAbsolutePath());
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

    private static String flowBodyText(String sig) {
        List<String> lines = flowLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void overlayMainOnlyCallsFiveBuilders() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_OVERLAY));
        assertTrue("addOverlayViews must stay small (was 62 lines): " + b.size(), b.size() <= 8);
        assertEquals("overlay statement list changed", Arrays.asList(OVERLAY_MAIN), statements(b));
    }

    @Test
    public void overlayHelpersFollowInZOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_OVERLAY);
        for (String sig : OVERLAY_HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow addOverlayViews: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void overlayHelpersKeepTheirGeometry() {
        String bar = bodyText(OVERLAY_HELPERS[0]);
        assertTrue(bar.contains("progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);"));
        assertTrue(bar.contains("ViewGroup.LayoutParams.MATCH_PARENT, dp(3));"));
        assertTrue(bar.contains("plp.gravity = Gravity.TOP;"));
        String st = bodyText(OVERLAY_HELPERS[1]);
        assertTrue(st.contains("statusText.setBackgroundColor(0xE6FFFFFF);"));
        assertTrue(st.contains("slp.topMargin = dp(3);"));
        String isl = bodyText(OVERLAY_HELPERS[2]);
        assertTrue(isl.contains("ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));"));
        assertTrue(isl.contains("ilp.topMargin = dp(10);"));
        assertTrue(isl.contains("island.setVisibility(View.GONE);"));
        String back = bodyText(OVERLAY_HELPERS[3]);
        assertTrue(back.contains("back.setText(\"‹\");"));
        assertTrue(back.contains("blp.gravity = Gravity.BOTTOM | Gravity.START;"));
        assertTrue(back.contains("blp.setMargins(dp(10), 0, 0, dp(14));"));
        assertTrue(back.contains("back.setOnClickListener(v -> goBackOrClose());"));
        String login = bodyText(OVERLAY_HELPERS[4]);
        assertTrue(login.contains("loginBar.setOnClickListener(v -> loginFlow.fillSavedLoginAsync());"));
        assertTrue(login.contains("loginBar.setOnLongClickListener(v -> { loginFlow.confirmForgetLogin(); return true; });"));
        assertTrue(login.contains("loginFlow.bindBar(loginBar);"));
        assertTrue(login.contains("glp.setMargins(dp(60), 0, dp(60), dp(16));"));
    }

    @Test
    public void fillMainOnlyOrchestrates() {
        List<String> b = bodyAt(flowLines(), signatureAt(flowLines(), SIG_FILL));
        assertTrue("fillSavedLogin must stay small (was 59 lines): " + b.size(), b.size() <= 20);
        assertEquals("fill statement list changed", Arrays.asList(FILL_MAIN), statements(b));
    }

    @Test
    public void fillNoLongerCarriesTheScriptOrDbWrites() {
        String all = String.join("\n", bodyAt(flowLines(), signatureAt(flowLines(), SIG_FILL)));
        assertFalse("main must not inline js", all.contains("getComputedStyle"));
        assertFalse("main must not query the db", all.contains("findWebLoginByHost("));
        assertFalse("main must not bump usage", all.contains("bumpWebLoginUse("));
        assertFalse("main must not parse json", all.contains("optBoolean("));
    }

    @Test
    public void fillHelpersFollowInPipelineOrder() {
        List<String> lines = flowLines();
        int prev = signatureAt(lines, SIG_FILL);
        for (String sig : FILL_HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow fillSavedLogin: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void scriptKeepsVisiblePasswordAndNativeSetter() {
        String js = flowBodyText(FILL_HELPERS[1]);
        assertTrue(js.contains("function vis(el){"));
        assertTrue(js.contains("if(!pw)return JSON.stringify({ok:false,why:'nopw'});"));
        assertTrue(js.contains("Object.getOwnPropertyDescriptor(proto,'value')"));
        assertTrue(js.contains("el.dispatchEvent(new Event('input',{bubbles:true}));"));
        assertTrue(js.contains("el.dispatchEvent(new Event('change',{bubbles:true}));"));
        assertTrue(js.contains("\"if(\" + (ju.isEmpty() ? \"false\" : \"true\") + \"&&u)set(u,\" + BrowserJs.jsString(ju) + \");\""));
        assertTrue(js.contains("\"set(pw,\" + BrowserJs.jsString(jp) + \");\""));
        assertTrue(js.contains("window.__vcLoginUser"));
        assertFalse("never auto submit", js.contains(".submit()"));
    }

    @Test
    public void lookupSucceededAndUsageKeepTheirContracts() {
        String lookup = flowBodyText(FILL_HELPERS[0]);
        assertTrue(lookup.contains("AppDatabase d = loginDb();"));
        assertTrue(lookup.contains("if (d != null) {"));
        assertTrue(lookup.contains("w = d.findWebLoginByHost(host);"));
        assertTrue(lookup.contains("return w;"));
        String ok = flowBodyText(FILL_HELPERS[2]);
        assertTrue(ok.contains("ok = new org.json.JSONObject(raw).optBoolean(\"ok\");"));
        assertTrue(ok.contains("return ok;"));
        String use = flowBodyText(FILL_HELPERS[3]);
        assertTrue(use.contains("if (d != null) {"));
        assertTrue(use.contains("d.bumpWebLoginUse(host);"));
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