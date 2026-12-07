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
 * 锁住第 306 轮对 GmBatchPanel.buildProviderPickCards 的拆分：原来 57 行里把「滚动容器 + 每张服务商卡
 * （勾选框、名称、模型数、地址、点击重刷）」都内联在循环里，现在单卡由一个方法造。
 *
 * <p>服务商勾选卡契约：点整张卡片切换选中（勾选框自身不接收点击），选中状态写进 pickedProviders（按列表下标），
 * 每次切换都用 styleProviderPickCard 重刷样式；卡间间距 dp(7)，整列在 dp(8) 下方以 1 权重占满剩余高度。
 */
public class GmBatchPanelProviderCardsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmBatchPicker.java";

    private static final String SIG =
            "   private void buildProviderPickCards(LinearLayout box, List<AppDatabase.GmProvider> providers, Set<Integer> pickedProviders) {";

    private static final String SIG_CARD =
            "   private LinearLayout buildProviderPickCard(AppDatabase.GmProvider p, int idx, Set<Integer> pickedProviders) {";

    private static final String[] MAIN = {
            "ScrollView sv = new ScrollView(this.activity);",
            "LinearLayout listCol = new LinearLayout(this.activity);",
            "listCol.setOrientation(LinearLayout.VERTICAL);",
            "sv.addView(listCol);",
            "LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);",
            "slp.setMargins(0, this.dp(8), 0, 0);",
            "for (int i = 0; i < providers.size(); ++i) {",
            "final int idx = i;",
            "AppDatabase.GmProvider p = providers.get(i);",
            "LinearLayout card = buildProviderPickCard(p, idx, pickedProviders);",
            "LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);",
            "clp.setMargins(0, 0, 0, this.dp(7));",
            "listCol.addView(card, clp);",
            "}",
            "box.addView(sv, slp);",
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
        fail("GmBatchPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyBuildsTheColumn() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildProviderPickCards must stay small (was 57 lines): " + b.size(), b.size() <= 20);
        assertEquals("provider picker statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesEachCard() {
        String all = bodyText(SIG);
        assertFalse("main must not build check boxes", all.contains("new CheckBox("));
        assertFalse("main must not style cards", all.contains("styleProviderPickCard("));
        assertFalse("main must not read provider text", all.contains("modelList().size()"));
    }

    @Test
    public void helperFollowsTheMainMethod() {
        List<String> lines = sourceLines();
        assertTrue(signatureAt(lines, SIG_CARD) > signatureAt(lines, SIG));
    }

    @Test
    public void cardKeepsCheckboxAndToggle() {
        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("cb.setClickable(false);"));
        assertTrue(b.contains("cb.setFocusable(false);"));
        assertTrue(b.contains("nameTv.setText(GmBatchText.providerName(p.name));"));
        assertTrue(b.contains("metaTv.setText(GmBatchText.providerCardMeta(p.modelList().size(), p.baseUrl));"));
        assertTrue(b.contains("card.addView(cb, new LinearLayout.LayoutParams(-2, -2));"));
        assertTrue(b.contains("final boolean[] on = {false};"));
        assertTrue(b.contains("if (on[0]) {"));
        assertTrue(b.contains("pickedProviders.add(idx);"));
        assertTrue(b.contains("} else {"));
        assertTrue(b.contains("pickedProviders.remove(idx);"));
        assertTrue(b.contains("return card;"));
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
        fail("GmBatchPanel.java not found");
    }
}