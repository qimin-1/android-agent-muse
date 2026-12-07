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
 * 锁住第 319 轮对 GmUiKit.addThinkRows 的拆分：原来 55 行把「每一档的行底、图标、标题+描述、选中对勾、点击
 * 回调、行距」全塞在循环体里，现在循环只做三步编排，单行与各部分各自成方法。
 *
 * <p>档位行契约：选中行用 accentSoft 底 + accent 描边、未选中用 surfaceInput + border；图标 16 号；标题选中时
 * accent 且加粗、未选中 text；描述恒 muted 11 号；选中行右侧加 ✓；点整行把下标交给 onPick 并关弹窗；非首行
 * 上边距 dp(2)。
 */
public class GmUiKitThinkRowsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmThinkPicker.java";

    private static final String SIG = "   private void addThinkRows(LinearLayout card, PopupWindow popup, String[] icons,";

    private static final String SIG_ROW = "   private LinearLayout buildThinkRow(String icon, String title, String desc, boolean selected) {";

    private static final String SIG_FRAME = "   private LinearLayout buildThinkRowFrame(boolean selected) {";

    private static final String SIG_TEXTS = "   private void addThinkTexts(LinearLayout row, String title, String desc, boolean selected) {";

    private static final String SIG_CHECK = "   private void addThinkCheck(LinearLayout row) {";

    private static final String SIG_PICK = "   private void wireThinkPick(LinearLayout row, int i, IntConsumer onPick, PopupWindow popup) {";

    private static final String SIG_PARAMS = "   private LinearLayout.LayoutParams buildThinkRowParams(int i) {";

    private static final String[] MAIN = {
            "for (int i = 0; i < titles.length; ++i) {",
            "boolean selected = i == current;",
            "LinearLayout row = buildThinkRow(icons[i], titles[i], descs[i], selected);",
            "wireThinkPick(row, i, onPick, popup);",
            "card.addView(row, buildThinkRowParams(i));",
            "}",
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
        fail("GmUiKit.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyLoopsThreeSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addThinkRows must stay tiny (was 55 lines): " + b.size(), b.size() <= 10);
        assertEquals("think rows statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRows() {
        String all = bodyText(SIG);
        assertFalse("main must not build views", all.contains("new TextView("));
        assertFalse("main must not style", all.contains("GradientDrawable"));
        assertFalse("main must not compute margins", all.contains("setMargins("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROW, SIG_FRAME, SIG_TEXTS, SIG_CHECK, SIG_PICK, SIG_PARAMS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rowKeepsCompositionOrder() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("LinearLayout row = buildThinkRowFrame(selected);"));
        assertTrue(b.contains("TextView ic = new TextView(this.activity);"));
        assertTrue(b.contains("ic.setText(icon);"));
        assertTrue(b.contains("ic.setTextSize(16.0F);"));
        assertTrue(b.contains("row.addView(ic);"));
        assertTrue(b.contains("addThinkTexts(row, title, desc, selected);"));
        assertTrue(b.contains("addThinkCheck(row);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void frameKeepsSelectedColors() {
        String b = bodyText(SIG_FRAME);
        assertTrue(b.contains("row.setOrientation(LinearLayout.HORIZONTAL);"));
        assertTrue(b.contains("row.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(b.contains("rowBg.setColor(selected ? this.col(color.accentSoft) : this.col(color.surfaceInput));"));
        assertTrue(b.contains("rowBg.setCornerRadius((float) this.dp(12));"));
        assertTrue(b.contains("rowBg.setStroke(this.dp(1), selected ? this.col(color.accent) : this.col(color.border));"));
        assertTrue(b.contains("row.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void textsKeepTitleAndDescriptionStyles() {
        String b = bodyText(SIG_TEXTS);
        assertTrue(b.contains("texts.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0F);"));
        assertTrue(b.contains("tlp.setMarginStart(this.dp(10));"));
        assertTrue(b.contains("t.setText(title);"));
        assertTrue(b.contains("t.setTextColor(selected ? this.col(color.accent) : this.col(color.text));"));
        assertTrue(b.contains("t.setTypeface(null, Typeface.BOLD);"));
        assertTrue(b.contains("d.setText(desc);"));
        assertTrue(b.contains("d.setTextColor(this.col(color.muted));"));
        assertTrue(b.contains("row.addView(texts, tlp);"));
        assertFalse("helper must not read the arrays", b.contains("titles[i]"));
    }

    @Test
    public void checkPickAndParamsStay() {
        String c = bodyText(SIG_CHECK);
        assertTrue(c.contains("check.setText(\"\u2713\");"));
        assertTrue(c.contains("check.setTextSize(15.0F);"));
        assertTrue(c.contains("row.addView(check);"));
        String p = bodyText(SIG_PICK);
        assertTrue(p.contains("final int popupIdx = i;"));
        assertTrue(p.contains("onPick.accept(popupIdx);"));
        assertTrue(p.contains("popup.dismiss();"));
        String m = bodyText(SIG_PARAMS);
        assertTrue(m.contains("LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);"));
        assertTrue(m.contains("if (i > 0) {"));
        assertTrue(m.contains("rowLp.setMargins(0, this.dp(2), 0, 0);"));
        assertTrue(m.contains("return rowLp;"));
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
        fail("GmUiKit.java not found");
    }
}