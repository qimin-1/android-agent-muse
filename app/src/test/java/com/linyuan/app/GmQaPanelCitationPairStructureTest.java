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
 * 锁住第 313 轮对 GmQaPanel.addCitationPair 的拆分：原来 61 行把「问答对卡片底、谁提问谁引用、问题块、回答块」
 * 串在一个方法里，现在卡片底留在主方法，三段内容各成一个方法。
 *
 * <p>问答对契约：卡片 surface 底 + 圆角 dp(11) + dp(1) 边框，卡间距 dp(8)；顶部是 accent 底的「谁 提问 · 谁
 * 引用了这组」；问题块用紫色系（0xFF7A4BD0 / 0xFFF3EEFC）；回答为空时显示「用户当时跳过了这题」且不画底，
 * 有回答时用绿色系（0xFF2E7D46 / 0xFFEAF5EC）。
 */
public class GmQaPanelCitationPairStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmQaPanel.java";

    private static final String SIG = "   private void addCitationPair(LinearLayout demandBody, AppDatabase.GmCitation x, int cAsk, int cQ, int cA, int cABg, int cQBg) {";

    private static final String SIG_WHO = "   private void addCitationWho(LinearLayout pair, AppDatabase.GmCitation x, int cAsk) {";

    private static final String SIG_Q = "   private void addCitationQuestion(LinearLayout pair, AppDatabase.GmCitation x, int cQ, int cQBg) {";

    private static final String SIG_A = "   private void addCitationAnswer(LinearLayout pair, AppDatabase.GmCitation x, int cA, int cABg) {";

    private static final String[] MAIN = {
            "LinearLayout pair = new LinearLayout(this.activity);",
            "pair.setOrientation(1);",
            "GradientDrawable pbg = new GradientDrawable();",
            "pbg.setColor(this.col(color.surface));",
            "pbg.setCornerRadius((float) this.dp(11));",
            "pbg.setStroke(this.dp(1), this.col(color.border));",
            "pair.setBackground(pbg);",
            "pair.setPadding(this.dp(11), this.dp(10), this.dp(11), this.dp(10));",
            "LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);",
            "plp.setMargins(0, 0, 0, this.dp(8));",
            "pair.setLayoutParams(plp);",
            "addCitationWho(pair, x, cAsk);",
            "addCitationQuestion(pair, x, cQ, cQBg);",
            "addCitationAnswer(pair, x, cA, cABg);",
            "demandBody.addView(pair);",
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
        fail("GmQaPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyBuildsFrameAndCallsBlocks() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addCitationPair must stay small (was 61 lines): " + b.size(), b.size() <= 24);
        assertEquals("citation pair statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTextViews() {
        String all = bodyText(SIG);
        assertFalse("main must not build text views", all.contains("new TextView("));
        assertFalse("main must not read citation text", all.contains("x.question"));
        assertFalse("main must not read answers", all.contains("x.answer"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_WHO, SIG_Q, SIG_A}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void whoLineKeepsFallbacks() {
        String b = bodyText(SIG_WHO);
        assertTrue(b.contains("String asker = x.asker == null || x.asker.trim().isEmpty() ? \"成员\" : x.asker.trim();"));
        assertTrue(b.contains("String by = x.memberName == null || x.memberName.trim().isEmpty() ? \"某角色\" : x.memberName.trim();"));
        assertTrue(b.contains("who.setText(\"\\ud83d\\udc64 \" + asker + \" 提问\u3000·\u3000\" + by + \" 引用了这组\");"));
        assertTrue(b.contains("who.setTextColor(0xFFFFFFFF);"));
        assertTrue(b.contains("wbg.setColor(cAsk);"));
        assertTrue(b.contains("wbg.setCornerRadius((float) this.dp(8));"));
        assertTrue(b.contains("pair.addView(who);"));
    }

    @Test
    public void questionBlockKeepsPurpleStyle() {
        String b = bodyText(SIG_Q);
        assertTrue(b.contains("q.setText(\"\u2753 问题：\" + (x.question == null ? \"\" : x.question.trim()));"));
        assertTrue(b.contains("q.setTextColor(cQ);"));
        assertTrue(b.contains("qbg.setColor(cQBg);"));
        assertTrue(b.contains("qbg.setCornerRadius((float) this.dp(9));"));
        assertTrue(b.contains("qlp.setMargins(0, this.dp(7), 0, 0);"));
        assertTrue(b.contains("pair.addView(q, qlp);"));
    }

    @Test
    public void answerBlockKeepsSkippedAndAnswered() {
        String b = bodyText(SIG_A);
        assertTrue(b.contains("if (x.answer == null || x.answer.trim().isEmpty()) {"));
        assertTrue(b.contains("a.setText(\"\u26aa 用户当时跳过了这题\");"));
        assertTrue(b.contains("a.setTextColor(this.col(color.muted));"));
        assertTrue(b.contains("a.setBackground(null);"));
        assertTrue(b.contains("a.setText(\"\u2705 用户当时的回答：\" + x.answer.trim());"));
        assertTrue(b.contains("a.setTextColor(cA);"));
        assertTrue(b.contains("abg.setColor(cABg);"));
        assertTrue(b.contains("alp.setMargins(0, this.dp(6), 0, 0);"));
        assertTrue(b.contains("pair.addView(a, alp);"));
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
        fail("GmQaPanel.java not found");
    }
}