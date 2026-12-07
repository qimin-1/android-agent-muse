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
 * 锁住 r630 对 BrowserPanel 的两刀：登录账号记忆（检测/预填/忘记/JS 桥）搬进 BrowserLoginFlow，
 * 纯 JS 片段与转义（click/type/buildLoginFill 的脚本、失败文案、json/url 工具）搬进 BrowserJs。
 *
 * <p>安全边界必须原样保留：JavascriptInterface 只暴露 save（只写不读），host 由原生用
 * web.getUrl() 取；预填脚本只找可见密码框、派发 input+change、永不自动提交。
 */
public class BrowserPanelSplitStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/BrowserPanel.java";

    private static final String FLOW = "src/main/java/com/linyuan/app/ui/BrowserLoginFlow.java";

    private static final String JS = "src/main/java/com/linyuan/app/ui/BrowserJs.java";

    private static final String NAV = "src/main/java/com/linyuan/app/ui/BrowserNavigator.java";

    private static final String FACTORY = "src/main/java/com/linyuan/app/ui/BrowserWebFactory.java";

    private static List<String> lines(String rel) {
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

    private static int bodySize(List<String> src, String sig) {
        int decl = -1;
        for (int i = 0; i < src.size(); i++) {
            if (src.get(i).equals(sig)) decl = i;
        }
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!src.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < src.size(); j++) {
            for (char c : src.get(j).toCharArray()) {
                if (c == '{') depth++;
                if (c == '}') depth--;
            }
            if (depth == 0) return j - open - 1;
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    @Test
    public void panelStaysUnderTheLineLimit() {
        int n = lines(PANEL).size();
        assertTrue("BrowserPanel is " + n + " lines", n <= 1000);
    }

    @Test
    public void partsCarryTheirResponsibilities() {
        String flow = String.join("\n", lines(FLOW));
        for (String moved : new String[]{
                "final class Bridge {",
                "@JavascriptInterface",
                "void startLoginDetect()",
                "void hideLoginBar()",
                "private void detectLoginForm()",
                "private void fillSavedLogin(String host)",
                "private AppDatabase.WebLogin lookupSavedLogin(String host)",
                "private String buildLoginFillJs(String ju, String jp)",
                "private static boolean loginFillSucceeded(String raw)",
                "private void markLoginUsed(String host)",
                "void confirmForgetLogin()"}) {
            assertTrue(moved + " must live in BrowserLoginFlow", flow.contains(moved));
        }
        String js = String.join("\n", lines(JS));
        for (String moved : new String[]{
                "static String jsonStr(String v)",
                "static String enc(String s)",
                "static String normalizeUrl(String url)",
                "static String clickByTextJs(String text)",
                "static String clickFailureText(org.json.JSONObject o, String text)",
                "static String typeIntoJs(String text, String into, boolean submit)",
                "static String typeIntoFailureText(org.json.JSONObject o)",
                "static String jsString(String s)"}) {
            assertTrue(moved + " must live in BrowserJs", js.contains(moved));
        }
    }

    @Test
    public void panelOnlyKeepsWiring() {
        String panel = String.join("\n", lines(PANEL));
        // 打开网址与 WebView 构造已外提；接线允许落在面板或新类里，但必须在三者之一。
        String all = panel + "\n" + String.join("\n", lines(NAV))
                + "\n" + String.join("\n", lines(FACTORY))
                + "\n" + String.join("\n", lines("src/main/java/com/linyuan/app/ui/BrowserPageOps.java"))
                + "\n" + String.join("\n", lines("src/main/java/com/linyuan/app/ui/BrowserOverlayViews.java"));
        for (String call : new String[]{
                "this.loginFlow = new BrowserLoginFlow(makeLoginHost());",
                "web.addJavascriptInterface(loginBridge, \"vcLogin\");",
                "loginFlow.bindBar(loginBar);",
                "loginFlow.hideLoginBar();",
                "loginFlow.startLoginDetect();",
                "BrowserJs.clickByTextJs(text)",
                "BrowserJs.typeIntoJs(text, into, submit)",
                "BrowserJs.normalizeUrl(url)"}) {
            assertTrue("missing wiring: " + call, all.contains(call));
        }
        // 搬走的实现不许回流
        for (String gone : new String[]{
                "private class LoginBridge",
                "private void detectLoginForm(",
                "private String buildLoginFillJs(",
                "findWebLoginByHost(",
                "private static String typeIntoJs(",
                "private static String clickByTextJs(",
                "private static String jsonStr("}) {
            assertFalse(gone + " must not be back in BrowserPanel", panel.contains(gone));
        }
    }

    @Test
    public void bridgeStaysWriteOnly() {
        String flow = String.join("\n", lines(FLOW));
        // 只暴露 save；没有任何读接口（load/read/get 之类）
        assertTrue(flow.contains("public void save(String json) {"));
        assertFalse("bridge must not expose reads", flow.contains("@JavascriptInterface\n        public String"));
        assertFalse("flow must not read stored passwords back to JS", flow.contains("return p0;"));
        assertTrue(flow.contains("if (p0.isEmpty() || p0.length() > 512) return;"));
        assertTrue(flow.contains("AppDatabase.hostOf(currentUrlSafe())"));
    }

    @Test
    public void jsHelperStaysAndroidFree() {
        for (String l : lines(JS)) {
            assertFalse("BrowserJs must not import android: " + l,
                    l.trim().startsWith("import android."));
        }
    }

    @Test
    public void hostFactoryStaysSmall() {
        int n = bodySize(lines(PANEL), "    private BrowserLoginFlow.Host makeLoginHost() {");
        assertTrue("makeLoginHost body is " + n + " lines (budget 25)", n <= 25);
    }

    @Test
    public void lineEndingsStayConsistent() {
        for (String rel : new String[]{PANEL, FLOW, JS}) {
            String text = raw(rel);
            int crlf = text.split("\r\n", -1).length - 1;
            int lf = text.split("\n", -1).length - 1;
            if (crlf > 0) assertEquals(rel + ": no bare LF lines when CRLF is used", crlf, lf);
            else assertEquals(rel + ": no stray CR when LF is used", 0,
                    text.split("\r", -1).length - 1);
        }
    }

    private static String raw(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
        return null;
    }
}