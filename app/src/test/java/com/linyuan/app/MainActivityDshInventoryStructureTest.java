package com.linyuan.app;

import com.linyuan.app.core.CommonLabels;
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
 * 锁住第 196 轮对 MainActivity.showDshInventoryDialog 的拆分：原来 64 行里连做「建卡片/滚动区并开窗 →
 * plugins.list 回调拼插件段 → settings.list 回调追加设置段」，现在主方法只开壳并串两次取数，
 * 文本拼装分给 buildDshPluginSummary / buildDshSettingsSummary。
 *
 * <p>这页是「插件与设置」只读总览：插件总数/启用数、最多 18 条启用名单、设置命名空间与可写性，
 * 以及首版只读的说明。两段文本必须首尾相接（中间恰好一个空行），否则用户会看到粘在一起的行。
 */
public class MainActivityDshInventoryStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/dsh/DshControl.java";

    private static final String SIG = "    private void showDshInventoryDialog() {";

    private static final String SIG_SHELL = "    private TextView showDshInventoryShell() {";

    private static final String SIG_PLUGIN =
            "    private String buildDshPluginSummary(boolean ok, JSONObject result, String error) {";

    private static final String SIG_SETTINGS =
            "    private String buildDshSettingsSummary(CharSequence current, boolean ok, JSONObject result,";

    private static final String[] MAIN = {
            "final TextView body = showDshInventoryShell();",
            "dshRpc(\"plugins.list\", new JSONObject(), (ok, result, error) -> {",
            "body.setText(buildDshPluginSummary(ok, result, error));",
            "dshRpc(\"settings.list\", new JSONObject(), (ok2, result2, error2) -> {",
            "body.setText(buildDshSettingsSummary(body.getText(), ok2, result2, error2));",
            "});",
            "});",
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
        fail("DshControl.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = DshSourceView.denorm(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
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
    public void mainOnlyOpensTheShellAndChainsTwoFetches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDshInventoryDialog must stay small (was 64 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTextOrTheDialog() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the card", all.contains("StyledDialog.card("));
        assertFalse("main must not build text", all.contains("StringBuilder"));
        assertFalse("main must not loop plugins", all.contains("for (int i = 0"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SHELL, SIG_PLUGIN, SIG_SETTINGS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void shellKeepsSizeAndCloseWiring() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("LinearLayout card = StyledDialog.card(this);"));
        assertTrue(b.contains("card.addView(StyledDialog.title(this, DshControlText.inventoryTitle()));"));
        assertTrue(b.contains("TextView body = StyledDialog.body(this, DshControlText.loading());"));
        assertTrue(b.contains("scroll.setMaxHeightPx(dp(430));"));
        assertTrue(b.contains("slp.topMargin = dp(4);"));
        assertTrue(b.contains("Button close = StyledDialog.ghostBtn(this, CommonLabels.close());"));
        assertTrue(b.contains("android.app.Dialog dlg = StyledDialog.show(this, card, 0.92f);"));
        assertTrue(b.contains("close.setOnClickListener(v -> dlg.dismiss());"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void pluginSummaryKeepsCountsAndCap() {
        String b = bodyText(SIG_PLUGIN);
        assertTrue(b.contains("sb.append(DshControlText.pluginsFailed(error));"));
        assertTrue(b.contains("JSONArray plugins = result.optJSONArray(\"plugins\");"));
        assertTrue(b.contains("int total = plugins == null ? 0 : plugins.length();"));
        assertTrue(b.contains("if (p != null && p.optBoolean(\"enabled\", false)) enabled++;"));
        assertTrue(b.contains("sb.append(DshControlText.pluginsHead(total, enabled));"));
        assertTrue(b.contains("shown < 18"));
        assertTrue(b.contains("sb.append(\"· \").append(jsonText(p, \"name\")).append(\"\\n\");"));
        assertTrue(b.contains("if (total > shown) sb.append(DshControlText.ellipsis());"));
        assertTrue(b.contains("return sb.toString();"));
    }

    @Test
    public void settingsSummaryAppendsAfterAParagraphBreak() {
        String b = bodyText(SIG_SETTINGS);
        assertTrue(b.contains("StringBuilder sb2 = new StringBuilder(current);"));
        assertTrue(b.contains("sb2.append(\"\\n\\n\");"));
        assertTrue(b.contains("sb2.append(DshControlText.settingsFailed(error));"));
        assertTrue(b.contains("sb2.append(DshControlText.namespacesHead(namespaces == null ? 0 : namespaces.length()));"));
        assertTrue(b.contains("sb2.append(DshControlText.writableSuffix(result.optBoolean(\"writable\", false)));"));
        assertTrue(b.contains("if (i > 0) sb2.append(\" · \");"));
        assertTrue(b.contains("sb2.append(jsonText(n, \"ns\"));"));
        assertTrue(b.contains("sb2.append(DshControlText.settingsFooter());"));
        assertTrue(b.contains("return sb2.toString();"));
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
                    if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("DshControl.java not found");
    }
}