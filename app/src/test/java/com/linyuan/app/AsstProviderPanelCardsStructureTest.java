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
 * 锁住第 252 轮对 AsstProviderPanel 两处装配的拆分：`addProviderCard`（60 行）与 `addToolRow`（69 行）。
 * 前者拆成外壳 / 主体 / 编辑键 / 删除键，后者拆成工具行 / 一键获取 / 测试全部 / 测试键布局参数。
 *
 * <p>服务商卡片承载编辑与删除两个入口（删除不可恢复、要重建列表并回调）；工具行承载「一键获取模型」
 * （后台拉取、去重入池、刷新勾选）与「测试全部模型」（逐个试、按钮改成 N 通 / M 不通）。文案与阈值
 * 都不能走动，否则用户会误删服务商或误判模型可用性。
 */
public class AsstProviderPanelCardsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/AsstProviderPanel.java";

    private static final String SIG_CARD = "    private void addProviderCard(LinearLayout list, AsstProviderStore.Prov p,";

    private static final String SIG_SHELL = "    private LinearLayout buildProviderCardShell() {";

    private static final String SIG_BODY = "    private LinearLayout buildProviderBody(AsstProviderStore.Prov p) {";

    private static final String SIG_EDIT = "    private void addProviderEditButton(LinearLayout card, AsstProviderStore.Prov p,";

    private static final String SIG_DEL = "    private void addProviderDeleteButton(LinearLayout card, final AsstProviderStore.Prov p,";

    private static final String SIG_ROW = "    private void addToolRow(LinearLayout root, EditText urlEd, EditText keyEd, List<String> modelSel,";

    private static final String SIG_ROW_SHELL = "    private LinearLayout buildProviderToolRow() {";

    private static final String SIG_FETCH = "    private TextView buildFetchModelsButton(EditText urlEd, EditText keyEd, final List<String> modelPool,";

    private static final String SIG_TEST = "    private TextView buildTestAllModelsButton(EditText urlEd, EditText keyEd,";

    private static final String SIG_PARAMS = "    private LinearLayout.LayoutParams providerTestAllParams() {";

    private static final String[] CARD_MAIN = {
            "LinearLayout card = buildProviderCardShell();",
            "card.addView(buildProviderBody(p));",
            "addProviderEditButton(card, p, rebuildOne, onChanged);",
            "addProviderDeleteButton(card, p, rebuildOne, onChanged);",
            "list.addView(card);",
    };

    private static final String[] ROW_MAIN = {
            "LinearLayout toolRow = buildProviderToolRow();",
            "toolRow.addView(buildFetchModelsButton(urlEd, keyEd, modelPool, renderModels),",
            "new LinearLayout.LayoutParams(0,",
            "ViewGroup.LayoutParams.WRAP_CONTENT, 1f));",
            "toolRow.addView(buildTestAllModelsButton(urlEd, keyEd, modelSel), providerTestAllParams());",
            "root.addView(toolRow);",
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
        fail("AsstProviderPanel.java not found from " + new File("").getAbsolutePath());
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
    public void providerCardOnlyAssemblesParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_CARD));
        assertTrue("addProviderCard must stay small (was 60 lines): " + b.size(), b.size() <= 10);
        assertEquals("card statement list changed", Arrays.asList(CARD_MAIN), statements(b));
    }

    @Test
    public void providerCardHelpersFollowInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_CARD);
        for (String sig : new String[]{SIG_SHELL, SIG_BODY, SIG_EDIT, SIG_DEL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void providerShellKeepsChrome() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("card.setOrientation(LinearLayout.HORIZONTAL);"));
        assertTrue(b.contains("cb.setCornerRadius(host.dp(12));"));
        assertTrue(b.contains("card.setPadding(host.dp(10), host.dp(8), host.dp(6), host.dp(8));"));
        assertTrue(b.contains("cp.setMargins(0, 0, 0, host.dp(6));"));
        assertTrue(b.contains("return card;"));
    }

    @Test
    public void providerBodyKeepsNameAndCount() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("nm.setText(\"🏢 \" + p.name);"));
        assertTrue(b.contains("nm.setTextSize(13);"));
        assertTrue(b.contains("meta.setText(AsstProviderText.meta(shortUrl(p.baseUrl), mc));"));
        assertTrue(b.contains("meta.setTextSize(11);"));
        assertTrue(b.contains("meta.setMaxLines(1);"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void providerButtonsKeepTargets() {
        String edit = bodyText(SIG_EDIT);
        assertTrue(edit.contains("Button edit = mkRowBtn(CommonLabels.edit(), host.col(R.color.accent));"));
        assertTrue(edit.contains("edit.setOnClickListener(v -> showAsstProviderEditor(p, rebuildOne, onChanged));"));
        assertTrue(edit.contains("elp.setMarginStart(host.dp(4));"));
        String del = bodyText(SIG_DEL);
        assertTrue(del.contains("Button del = mkRowBtn(CommonLabels.delete(), host.col(R.color.danger));"));
        assertTrue(del.contains("host.showStyledConfirm(AsstProviderText.deleteTitle(),"));
        assertTrue(del.contains("AsstProviderText.deleteMessage(p.name),"));
        assertTrue(del.contains("AsstProviderStore.delete(act, p.id);"));
        assertTrue(del.contains("rebuildOne.run();"));
        assertTrue(del.contains("dlp.setMarginStart(host.dp(2));"));
    }

    @Test
    public void toolRowOnlyAssemblesParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_ROW));
        assertTrue("addToolRow must stay small (was 69 lines): " + b.size(), b.size() <= 12);
        assertEquals("tool row statement list changed", Arrays.asList(ROW_MAIN), statements(b));
    }

    @Test
    public void toolRowHelpersFollowInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_ROW);
        for (String sig : new String[]{SIG_ROW_SHELL, SIG_FETCH, SIG_TEST, SIG_PARAMS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void fetchButtonKeepsDedupeAndToast() {
        String b = bodyText(SIG_FETCH);
        assertTrue(b.contains("TextView fetch = mkSheetBtn(AsstProviderText.fetchModels());"));
        assertTrue(b.contains("if (bu.isEmpty()) { host.toast(AsstProviderText.urlFirst()); return; }"));
        assertTrue(b.contains("host.toast(AsstProviderText.fetching());"));
        assertTrue(b.contains("final List<String> fetched = AiClient.fetchModelList(bu, ak);"));
        assertTrue(b.contains("if (!modelPool.contains(m)) { modelPool.add(m); added++; }"));
        assertTrue(b.contains("renderModels[0].run();"));
        assertTrue(b.contains("host.toast(AsstProviderText.fetched(fetched.size(), added));"));
        assertTrue(b.contains("act.runOnUiThread(() -> host.toast(AsstProviderText.fetchFailed(msg)));"));
        assertTrue(b.contains("return fetch;"));
    }

    @Test
    public void testAllButtonKeepsCounts() {
        String b = bodyText(SIG_TEST);
        assertTrue(b.contains("TextView testAll = mkSheetBtn(AsstProviderText.testAll());"));
        assertTrue(b.contains("if (list.isEmpty()) { host.toast(AsstProviderText.nothingToTest()); return; }"));
        assertTrue(b.contains("if (r != null && r.startsWith(\"✅\")) ok++; else fail++;"));
        assertTrue(b.contains("btn.setText(AsstProviderText.testResultLabel(fOk, fFail));"));
        assertTrue(b.contains("host.toast(AsstProviderText.testFinished(fOk, fFail));"));
        assertTrue(b.contains("return testAll;"));
    }

    @Test
    public void paramsHelperKeepsSixDpSpacing() {
        String b = bodyText(SIG_PARAMS);
        assertTrue(b.contains("LinearLayout.LayoutParams talp = new LinearLayout.LayoutParams(0,"));
        assertTrue(b.contains("talp.setMarginStart(host.dp(6));"));
        assertTrue(b.contains("return talp;"));
    }

    @Test
    public void mainsNoLongerBuildViews() {
        String card = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_CARD)));
        assertFalse("card main must not build the background", card.contains("GradientDrawable"));
        String row = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_ROW)));
        assertFalse("tool row main must not create buttons", row.contains("mkSheetBtn("));
        assertFalse("tool row main must not spawn threads", row.contains("new Thread("));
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
        fail("AsstProviderPanel.java not found");
    }
}