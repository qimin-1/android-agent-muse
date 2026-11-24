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
 * 锁住第 249 轮对 SubAgentManagerPanel.showManager 的拆分：原来 66 行里「弹窗外壳 → 🧩头 + 新建 →
 * 限高滚动区与首次填充 → 关闭行 → 窗口参数与显示」连写；第 249 轮把外壳与「透明窗 + 92% 宽」抽成与记录弹窗
 * 共用的实现（同名实现只保留一份），r625 起这份共用实现落在 `ui/SubAgentLogSheet.buildSheetRoot` /
 * `showSheetDialog`，管理弹窗改成静态调用。
 *
 * <p>管理弹窗是子智能体的总入口：新建后必须刷新列表并回调、关闭时也要回调、列表限高是屏高 62% 减 140dp。
 * 共用外壳必须只声明一次，否则两处尺寸会各自漂移。
 */
public class SubAgentManagerPanelManagerDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/SubAgentManagerPanel.java";

    private static final String SHEET = "src/main/java/com/linyuan/app/ui/SubAgentLogSheet.java";

    private static final String SIG = "    public void showManager(final String agentId, final Runnable onChanged) {";

    private static final String SIG_ROOT = "    static LinearLayout buildSheetRoot(Activity act, Host ui) {";

    private static final String SIG_HEAD = "    private LinearLayout buildSubAgentManagerHead(final String agentId, final Runnable[] refresh,";

    private static final String SIG_SCROLL = "    private void addSubAgentManagerScroll(LinearLayout root, final Runnable[] refresh,";

    private static final String SIG_CLOSE = "    private LinearLayout buildSubAgentManagerCloseRow(final Dialog d, final Runnable onChanged) {";

    private static final String SIG_SHOW = "    static void showSheetDialog(Dialog d, LinearLayout root, Host ui) {";

    private static final String[] MAIN = {
            "final Dialog d = new Dialog(act);",
            "LinearLayout root = SubAgentLogSheet.buildSheetRoot(act, logSheetHost);",
            "final Runnable[] refresh = new Runnable[1];",
            "root.addView(buildSubAgentManagerHead(agentId, refresh, onChanged));",
            "addSubAgentManagerScroll(root, refresh, agentId, onChanged);",
            "root.addView(buildSubAgentManagerCloseRow(d, onChanged));",
            "SubAgentLogSheet.showSheetDialog(d, root, logSheetHost);",
    };

    private static List<String> cache;

    private static List<String> sheetCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = linesOf(REL, "SubAgentManagerPanel.java");
    }

    private static synchronized List<String> sheetLines() {
        if (sheetCache != null) return sheetCache;
        return sheetCache = linesOf(SHEET, "SubAgentLogSheet.java");
    }

    private static List<String> linesOf(String rel, String label) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(label + " not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesSevenSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showManager must stay small (was 66 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the background", all.contains("GradientDrawable"));
        assertFalse("main must not build the scroll view", all.contains("MaxHeightScrollView"));
        assertFalse("main must not touch the window", all.contains("getWindow()"));
        assertFalse("main must not fill the list", all.contains("buildSubAgentList("));
    }

    @Test
    public void sharedChromeIsDeclaredOnce() {
        List<String> sheet = sheetLines();
        assertTrue("sheet root must exist", signatureAt(sheet, SIG_ROOT) >= 0);
        assertTrue("sheet dialog must exist", signatureAt(sheet, SIG_SHOW) >= 0);
        int roots = 0;
        int shows = 0;
        for (String l : sheet) {
            if (l.trim().startsWith("static ") && l.contains(" buildSheetRoot(")) roots++;
            if (l.trim().startsWith("static ") && l.contains(" showSheetDialog(")) shows++;
        }
        assertEquals("shared root must be declared exactly once", 1, roots);
        assertEquals("shared show helper must be declared exactly once", 1, shows);
        // 面板只许调用，不许再自己声明一份
        for (String l : sourceLines()) {
            assertFalse("panel must not redeclare the shared root", l.contains(" buildSubAgentSheetRoot("));
            assertFalse("panel must not redeclare the shared show", l.contains(" showSubAgentSheetDialog("));
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_HEAD, SIG_SCROLL, SIG_CLOSE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void headKeepsNewButtonAndCallback() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("t.setText(SubAgentManagerText.title());"));
        assertTrue(b.contains("t.setTextSize(15);"));
        assertTrue(b.contains("head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));"));
        assertTrue(b.contains("TextView add = mkSheetBtn(SubAgentManagerText.newButton());"));
        assertTrue(b.contains("add.setOnClickListener(v -> showSubAgentEditor(agentId, null, () -> {"));
        assertTrue(b.contains("if (refresh[0] != null) refresh[0].run();"));
        assertTrue(b.contains("if (onChanged != null) onChanged.run();"));
        assertTrue(b.contains("return head;"));
    }

    @Test
    public void scrollKeepsMaxHeightAndInitialFill() {
        String b = bodyText(SIG_SCROLL);
        assertTrue(b.contains("final LinearLayout listBox = new LinearLayout(act);"));
        assertTrue(b.contains("sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.62f)"));
        assertTrue(b.contains("- host.dp(140));"));
        assertTrue(b.contains("root.addView(sc, new LinearLayout.LayoutParams("));
        assertTrue(b.contains("refresh[0] = () -> buildSubAgentList(listBox, agentId, refresh[0], onChanged);"));
        assertTrue(b.contains("refresh[0].run();"));
    }

    @Test
    public void closeRowKeepsCallback() {
        String b = bodyText(SIG_CLOSE);
        assertTrue(b.contains("row.setGravity(Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, host.dp(8), 0, 0);"));
        assertTrue(b.contains("TextView close = mkSheetBtn(CommonLabels.close());"));
        assertTrue(b.contains("close.setBackgroundResource(R.drawable.btn_ghost);"));
        assertTrue(b.contains("d.dismiss();"));
        assertTrue(b.contains("if (onChanged != null) onChanged.run();"));
        assertTrue(b.contains("return row;"));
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
        fail("SubAgentManagerPanel.java not found");
    }
}