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
 * 锁住第 309 轮对 GmRolePickerPanel.buildRoleRender 的拆分：原来 70 行把「清列表、过滤、每行（底/标题/副标题/
 * 已在本群标记/点击勾选）、空态提示」全塞在一个 lambda 里，现在外层只做三段编排，逐行与空态各自成方法。
 *
 * <p>角色行契约：已在群的行不能点（只显示「✓ 已在本群」），底用 surfaceInput；未在群的行按勾选状态换
 * accentSoft 底与 accent 描边，点整行在 checked 里增删后立即重跑 render；搜索词为空或命中名字才显示；一条都没
 * 命中时给「没有匹配的角色」提示。
 */
public class GmRolePickerPanelRenderStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRolePickerPanel.java";

    private static final String SIG = "   private Runnable[] buildRoleRender(LinearLayout list, List<String[]> candidates,";

    private static final String SIG_ROWS = "   private int renderRoleRows(LinearLayout list, List<String[]> candidates, Set<String> inRoom,";

    private static final String SIG_ROW = "   private LinearLayout buildRoleRow(String[] c, int i, Set<String> inRoom, Set<Integer> checked,";

    private static final String SIG_TAG = "   private void addRoleInRoomTag(LinearLayout row) {";

    private static final String SIG_CLICK = "   private void wireRoleRowClick(LinearLayout row, int i, Set<Integer> checked, Runnable[] render) {";

    private static final String SIG_EMPTY = "   private void addRoleEmptyHint(LinearLayout list) {";

    private static final String[] MAIN = {
            "final Runnable[] render = new Runnable[1];",
            "render[0] = () -> {",
            "list.removeAllViews();",
            "String kw = keyword[0].trim();",
            "int shown = renderRoleRows(list, candidates, inRoom, checked, kw, render);",
            "if (shown == 0) {",
            "addRoleEmptyHint(list);",
            "}",
            "};",
            "return render;",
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
        fail("GmRolePickerPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyOrchestrates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildRoleRender must stay small (was 70 lines): " + b.size(), b.size() <= 14);
        assertEquals("role render statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRows() {
        String all = bodyText(SIG);
        assertFalse("main must not build rows", all.contains("new LinearLayout("));
        assertFalse("main must not style", all.contains("GradientDrawable"));
        assertFalse("main must not contain the loop", all.contains("for (int i = 0"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROWS, SIG_ROW, SIG_TAG, SIG_CLICK, SIG_EMPTY}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rowsKeepFilterAndSpacing() {
        String b = bodyText(SIG_ROWS);
        assertTrue(b.contains("int shown = 0;"));
        assertTrue(b.contains("if (kw.isEmpty() || c[0].contains(kw)) {"));
        assertTrue(b.contains("++shown;"));
        assertTrue(b.contains("LinearLayout row = buildRoleRow(c, i, inRoom, checked, render);"));
        assertTrue(b.contains("rlp.setMargins(0, 0, 0, this.dp(8));"));
        assertTrue(b.contains("list.addView(row, rlp);"));
        assertTrue(b.contains("return shown;"));
    }

    @Test
    public void rowKeepsColorsAndSubtitle() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("boolean already = inRoom.contains(c[0]);"));
        assertTrue(b.contains("boolean isChecked = checked.contains(i);"));
        assertTrue(b.contains("rowBg.setColor(already ? this.col(color.surfaceInput) : (isChecked ? this.col(color.accentSoft) : 0));"));
        assertTrue(b.contains("rowBg.setCornerRadius((float) this.dp(12));"));
        assertTrue(b.contains("rowBg.setStroke(this.dp(1), isChecked ? this.col(color.accent) : this.col(color.border));"));
        assertTrue(b.contains("row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));"));
        assertTrue(b.contains("t.setText(GmRolePickerText.rowTitle(c[1], c[0], c[5]));"));
        assertTrue(b.contains("sub.setText(GmRolePickerText.rowSubtitle(c[2]));"));
        assertTrue(b.contains("sub.setLineSpacing((float) this.dp(2), 1.0F);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void inRoomTagAndClickKeepBehaviour() {
        String tag = bodyText(SIG_TAG);
        assertTrue(tag.contains("tag.setText(GmRolePickerText.inRoomTag());"));
        assertTrue(tag.contains("tag.setTextColor(this.col(color.accent));"));
        assertTrue(tag.contains("row.addView(tag);"));
        String click = bodyText(SIG_CLICK);
        assertTrue(click.contains("final int idx = i;"));
        assertTrue(click.contains("if (checked.contains(idx)) {"));
        assertTrue(click.contains("checked.remove(idx);"));
        assertTrue(click.contains("checked.add(idx);"));
        assertTrue(click.contains("render[0].run();"));
    }

    @Test
    public void emptyHintStays() {
        String b = bodyText(SIG_EMPTY);
        assertTrue(b.contains("empty.setText(GmRolePickerText.empty());"));
        assertTrue(b.contains("empty.setTextColor(this.col(color.muted));"));
        assertTrue(b.contains("empty.setTextSize(12.0F);"));
        assertTrue(b.contains("list.addView(empty);"));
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
        fail("GmRolePickerPanel.java not found");
    }
}