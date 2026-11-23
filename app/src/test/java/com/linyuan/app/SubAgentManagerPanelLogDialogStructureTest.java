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
 * 锁住第 248 轮对 SubAgentManagerPanel.showSubAgentLog 的拆分：原来 68 行里「弹窗外壳 → 📒头与清空 →
 * 限高滚动区 → 关闭行 → 窗口参数与显示」连写，现在主方法只剩六步装配。
 *
 * <p>记录弹窗是子智能体任务的审计入口：限高必须是屏高 68% 再减 150dp、清空要二次确认并声明不可恢复、
 * 清空后要原地重开本弹窗、默认宽度 92%。任何一处走动都会让长日志看不全或误清记录。
 */
public class SubAgentManagerPanelLogDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/SubAgentManagerPanel.java";

    private static final String SIG = "    private void showSubAgentLog(final String agentId, final SubAgentStore.Sub s) {";

    private static final String SIG_ROOT = "    private LinearLayout buildSubAgentSheetRoot() {";

    private static final String SIG_HEAD = "    private LinearLayout buildSubAgentLogHead(final Dialog d, final String agentId,";

    private static final String SIG_SCROLL = "    private void addSubAgentLogScroll(LinearLayout root, SubAgentStore.Sub s) {";

    private static final String SIG_CLOSE = "    private LinearLayout buildSubAgentLogCloseRow(final Dialog d) {";

    private static final String SIG_SHOW = "    private void showSubAgentSheetDialog(Dialog d, LinearLayout root) {";

    private static final String[] MAIN = {
            "final Dialog d = new Dialog(act);",
            "LinearLayout root = buildSubAgentSheetRoot();",
            "root.addView(buildSubAgentLogHead(d, agentId, s));",
            "addSubAgentLogScroll(root, s);",
            "root.addView(buildSubAgentLogCloseRow(d));",
            "showSubAgentSheetDialog(d, root);",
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
        fail("SubAgentManagerPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesSixSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showSubAgentLog must stay small (was 68 lines): " + b.size(), b.size() <= 10);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the background", all.contains("GradientDrawable"));
        assertFalse("main must not build the scroll view", all.contains("MaxHeightScrollView"));
        assertFalse("main must not touch the window", all.contains("getWindow()"));
        assertFalse("main must not fill log rows", all.contains("buildSubAgentLog("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROOT, SIG_HEAD, SIG_SCROLL, SIG_CLOSE, SIG_SHOW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rootKeepsRoundedSurface() {
        String b = bodyText(SIG_ROOT);
        assertTrue(b.contains("root.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("bg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(host.dp(18));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));"));
        assertTrue(b.contains("return root;"));
    }

    @Test
    public void headKeepsIconAndClearConfirm() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("head.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(b.contains("t.setText(SubAgentManagerText.logTitle(s.name));"));
        assertTrue(b.contains("t.setTextSize(15);"));
        assertTrue(b.contains("t.setEllipsize(android.text.TextUtils.TruncateAt.END);"));
        assertTrue(b.contains("head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));"));
        assertTrue(b.contains("TextView clear = mkSheetBtn(SubAgentManagerText.clearButton());"));
        assertTrue(b.contains("host.showStyledConfirm(SubAgentManagerText.clearTitle(),"));
        assertTrue(b.contains("SubAgentManagerText.clearMessage(s.name)"));
        assertTrue(b.contains("SubAgentLog.clear(act, s.id);"));
        assertTrue(b.contains("showSubAgentLog(agentId, s);"));
        assertTrue(b.contains("head.addView(clear);"));
        assertTrue(b.contains("return head;"));
    }

    @Test
    public void scrollKeepsMaxHeightAndFillsRows() {
        String b = bodyText(SIG_SCROLL);
        assertTrue(b.contains("final LinearLayout listBox = new LinearLayout(act);"));
        assertTrue(b.contains("MaxHeightScrollView sc = new MaxHeightScrollView(act);"));
        assertTrue(b.contains("sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.68f)"));
        assertTrue(b.contains("- host.dp(150));"));
        assertTrue(b.contains("sc.addView(listBox);"));
        assertTrue(b.contains("slp.setMargins(0, host.dp(8), 0, 0);"));
        assertTrue(b.contains("root.addView(sc, slp);"));
        assertTrue(b.contains("buildSubAgentLog(listBox, s);"));
    }

    @Test
    public void closeRowKeepsGhostButton() {
        String b = bodyText(SIG_CLOSE);
        assertTrue(b.contains("row.setGravity(Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, host.dp(8), 0, 0);"));
        assertTrue(b.contains("TextView close = mkSheetBtn(CommonLabels.close());"));
        assertTrue(b.contains("close.setBackgroundResource(R.drawable.btn_ghost);"));
        assertTrue(b.contains("close.setOnClickListener(v -> d.dismiss());"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void showKeepsTransparentWindowAndWidth() {
        String b = bodyText(SIG_SHOW);
        assertTrue(b.contains("d.setContentView(root);"));
        assertTrue(b.contains("d.getWindow().setBackgroundDrawable(new ColorDrawable(0));"));
        assertTrue(b.contains("lp.width = host.dialogWidthPx(0.92F);"));
        assertTrue(b.contains("lp.height = WindowManager.LayoutParams.WRAP_CONTENT;"));
        assertTrue(b.contains("d.show();"));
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