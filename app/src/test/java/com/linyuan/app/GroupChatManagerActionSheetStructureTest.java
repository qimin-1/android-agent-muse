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
 * 锁住第 207 轮对 GroupChatManager.showActionSheet 的拆分：原来 60 行里连做「底板+标题 → 选项列表 →
 * 取消按钮 → 窗口尺寸 → show」，现在主方法只有 8 条装配语句，四段细节各成方法。
 *
 * <p>动作单是群聊里最常用的二级菜单：宽 86%、高按「130dp + 76dp×项数」估且不超过 85% 屏高；
 * 点项必须先关窗再回调。尺寸公式或顺序一变，长列表就会溢出屏幕底部。
 */
public class GroupChatManagerActionSheetStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG =
            "   private void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick) {";

    private static final String SIG_SHELL =
            "   private void buildActionSheetShell(LinearLayout box, String title) {";

    private static final String SIG_ROWS =
            "   private void addActionSheetRows(LinearLayout box, String[] opts, final Dialog dlg,";

    private static final String SIG_CANCEL =
            "   private void addActionSheetCancel(LinearLayout box, final Dialog dlg) {";

    private static final String SIG_WINDOW = "   private void sizeActionSheetWindow(Dialog dlg, int optionCount) {";

    private static final String[] MAIN = {
            "LinearLayout box = new LinearLayout(this.activity);",
            "buildActionSheetShell(box, title);",
            "final Dialog dlg = new Dialog(this.activity);",
            "addActionSheetRows(box, opts, dlg, onPick);",
            "addActionSheetCancel(box, dlg);",
            "dlg.setContentView(box);",
            "sizeActionSheetWindow(dlg, opts.length);",
            "dlg.show();",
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
        fail("GroupChatManager.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheDialog() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showActionSheet must stay small (was 60 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesOrLoops() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not style the box", all.contains("GradientDrawable"));
        assertFalse("main must not loop options", all.contains("for (int i = 0"));
        assertFalse("main must not size the window", all.contains("0.86F"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SHELL, SIG_ROWS, SIG_CANCEL, SIG_WINDOW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void shellKeepsCornersPaddingAndOptionalTitle() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("box.setOrientation(1);"));
        assertTrue(b.contains("bg.setColor(this.col(color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius((float) this.dp(20));"));
        assertTrue(b.contains("bg.setStroke(this.dp(1), this.col(color.border));"));
        assertTrue(b.contains("box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(12));"));
        assertTrue(b.contains("if (title != null && !title.isEmpty()) {"));
        assertTrue(b.contains("h.setTextSize(16.0F);"));
        assertTrue(b.contains("box.addView(h);"));
    }

    @Test
    public void rowsKeepScrollClickAndCardStyle() {
        String b = bodyText(SIG_ROWS);
        assertTrue(b.contains("ScrollView sv = new ScrollView(this.activity);"));
        assertTrue(b.contains("LinearLayout rows = new LinearLayout(this.activity);"));
        assertTrue(b.contains("for (int i = 0; i < opts.length; i++) {"));
        assertTrue(b.contains("final int idx = i;"));
        assertTrue(b.contains("row.setTextSize(14.0F);"));
        assertTrue(b.contains("row.setPadding(this.dp(14), this.dp(13), this.dp(14), this.dp(13));"));
        assertTrue(b.contains("rbg.setCornerRadius((float) this.dp(12));"));
        assertTrue(b.contains("rlp.setMargins(0, this.dp(8), 0, 0);"));
        assertTrue(b.contains("row.setOnClickListener((v) -> { dlg.dismiss(); if (onPick != null) onPick.accept(idx); });"));
        assertTrue(b.contains("rows.addView(row, rlp);"));
        assertTrue(b.contains("new LinearLayout.LayoutParams(-1, 0, 1.0F)"));
        assertTrue(b.contains("box.addView(sv, svlp);"));
    }

    @Test
    public void cancelOnlyDismisses() {
        String b = bodyText(SIG_CANCEL);
        assertTrue(b.contains("Button cancel = this.ghostButton("));
        assertTrue(b.contains("clp.setMargins(0, this.dp(12), 0, 0);"));
        assertTrue(b.contains("cancel.setOnClickListener((v) -> dlg.dismiss());"));
        assertTrue(b.contains("box.addView(cancel, clp);"));
    }

    @Test
    public void windowKeepsTheEstimateFormula() {
        String b = bodyText(SIG_WINDOW);
        assertTrue(b.contains("if (dlg.getWindow() != null) {"));
        assertTrue(b.contains("new ColorDrawable(0)"));
        assertTrue(b.contains("* 0.86F"));
        assertTrue(b.contains("int estDp = 130 + optionCount * 76;"));
        assertTrue(b.contains("* 0.85F"));
        assertTrue(b.contains("lp.height = Math.min(this.dp(estDp), maxPx);"));
        assertTrue(b.contains("dlg.getWindow().setAttributes(lp);"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("GroupChatManager.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GroupChatManager.java not found");
    }
}