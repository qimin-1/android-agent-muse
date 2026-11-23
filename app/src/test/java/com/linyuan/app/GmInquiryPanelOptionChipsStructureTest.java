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
 * 锁住第 299 轮对 GmInquiryPanel.addInquiryOptionChips 的拆分：原来 63 行把「提示、回填、每个 chip 的建法与
 * 点击重刷」全挤在一起，现在各自成方法，主方法只跑循环。
 *
 * <p>选项 chip 的行为契约：单选时点新项会清掉旧项；多选可叠加；点一次把已选项按「；」写回输入框并把光标放末尾；
 * 每个 chip 的底色/描边/字色随选中态在 accent / surface / border / onAccent 之间切换。
 */
public class GmInquiryPanelOptionChipsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmInquiryPanel.java";

    private static final String SIG =
            "   private void addInquiryOptionChips(LinearLayout box, AppDatabase.GmInquiryItem it, android.widget.EditText ans) {";

    private static final String SIG_HINT = "   private TextView buildOptionHint(AppDatabase.GmInquiryItem it) {";

    private static final String SIG_PRE = "   private java.util.LinkedHashSet<String> preselectOptions(AppDatabase.GmInquiryItem it) {";

    private static final String SIG_CHIP = "   private TextView buildOptionChip(String optText, int oi, boolean preOn) {";

    private static final String SIG_TOGGLE = "   private void toggleOptionPick(java.util.Set<String> picked, String optText, boolean multi) {";

    private static final String SIG_REFRESH = "   private void refreshOptionChips(java.util.List<TextView> chips, java.util.Set<String> picked,";

    private static final String[] MAIN = {
            "if (it.hasOptions()) {",
            "TextView optHint = buildOptionHint(it);",
            "box.addView(optHint);",
            "final boolean multi = it.multi;",
            "final java.util.LinkedHashSet<String> picked = preselectOptions(it);",
            "final java.util.List<TextView> chips = new java.util.ArrayList<>();",
            "for (int oi = 0; oi < it.options.size(); oi++) {",
            "final String optText = it.options.get(oi);",
            "final TextView chip = buildOptionChip(optText, oi, picked.contains(optText));",
            "LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);",
            "olp.setMargins(0, 0, 0, this.dp(5));",
            "chip.setOnClickListener((v) -> {",
            "toggleOptionPick(picked, optText, multi);",
            "refreshOptionChips(chips, picked, it, ans);",
            "});",
            "chips.add(chip);",
            "box.addView(chip, olp);",
            "}",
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
        fail("GmInquiryPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyRunsTheLoop() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addInquiryOptionChips must stay small (was 63 lines): " + b.size(), b.size() <= 24);
        assertEquals("option chips statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesChips() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build chip gradients", all.contains("new GradientDrawable"));
        assertFalse("main must not compute checkbox state", all.contains("picked.contains(optText) ?"));
        assertFalse("main must not write the answer", all.contains("ans.setText("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_HINT, SIG_PRE, SIG_CHIP, SIG_TOGGLE, SIG_REFRESH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void hintAndPreselectKeepRules() {
        String hint = bodyText(SIG_HINT);
        assertTrue(hint.contains("optHint.setText(GmInquiryText.optionHint(it.multi));"));
        assertTrue(hint.contains("optHint.setTextSize(10.0F);"));
        assertTrue(hint.contains("optHint.setPadding(0, 0, 0, this.dp(4));"));
        String pre = bodyText(SIG_PRE);
        assertTrue(pre.contains("if (it.answer != null && !it.answer.trim().isEmpty()) {"));
        assertTrue(pre.contains("for (String seg : it.answer.split(GmInquiryText.answerSplitRegex())) {"));
        assertTrue(pre.contains("if (!s.isEmpty() && it.options.contains(s)) picked.add(s);"));
        assertTrue(pre.contains("return picked;"));
    }

    @Test
    public void chipKeepsLetterAndStates() {
        String b = bodyText(SIG_CHIP);
        assertTrue(b.contains("chip.setText(GmInquiryText.optionChip(oi, optText));"));
        assertTrue(b.contains("obg.setColor(this.col(preOn ? color.accent : color.surface));"));
        assertTrue(b.contains("obg.setCornerRadius((float)this.dp(10));"));
        assertTrue(b.contains("obg.setStroke(this.dp(1), this.col(preOn ? color.accent : color.border));"));
        assertTrue(b.contains("if (preOn) chip.setTextColor(this.col(color.onAccent));"));
        assertTrue(b.contains("return chip;"));
    }

    @Test
    public void toggleAndRefreshKeepPickSemantics() {
        String t = bodyText(SIG_TOGGLE);
        assertTrue(t.contains("if (picked.contains(optText)) {"));
        assertTrue(t.contains("picked.remove(optText);"));
        assertTrue(t.contains("if (!multi) picked.clear();"));
        assertTrue(t.contains("picked.add(optText);"));
        String r = bodyText(SIG_REFRESH);
        assertTrue(r.contains("boolean on = picked.contains(it.options.get(k));"));
        assertTrue(r.contains("g.setStroke(this.dp(1), on ? this.col(color.accent) : this.col(color.border));"));
        assertTrue(r.contains("cv.setTextColor(on ? this.col(color.onAccent) : this.col(color.text));"));
        assertTrue(r.contains("ans.setText(String.join(GmInquiryText.joinDelimiter(), picked));"));
        assertTrue(r.contains("ans.setSelection(ans.getText().length());"));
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
        fail("GmInquiryPanel.java not found");
    }
}