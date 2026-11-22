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
 * 锁住第 246 轮对 BrowserIslandView.renderSplitText 的拆分：原来 70 行里「露出左右标签 → 窗口边界 →
 * 朗读源复位 → 推进跑马灯 → 代理对不切半 → 补全角空格 → 切左右两栏」连写，现在主方法只保留推进与切分骨架。
 *
 * <p>这是语音助手气泡的分行跑马灯：漏掉低代理项修正会把 emoji 切成半个、补空格用错字符会让窗口抖动、
 * 只有左右两半都变化时才 setText，否则每次排版都打断动画。
 */
public class BrowserIslandViewSplitTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/BrowserIslandView.java";

    private static final String SIG = "    private void renderSplitText(String full, boolean spoken) {";

    private static final String SIG_VISIBLE = "    private void ensureSplitLabelsVisible() {";

    private static final String SIG_SOURCE = "    private void updateMarqueeSource(String full, boolean spoken) {";

    private static final String SIG_WINDOW = "    private static String buildMarqueeWindow(String body, int totalChars, int shownEnd, int len) {";

    private static final String SIG_HALVES = "    private void applySplitHalves(String win) {";

    private static final String[] MAIN = {
            "ensureSplitLabelsVisible();",
            "if (full == null) full = \"\";",
            "int len = full.length();",
            "int totalChars = Math.max(4, charsLeft + charsRight);",
            "int hardMax = len + totalChars;",
            "if (shownEnd > hardMax) shownEnd = hardMax;",
            "if (shownEnd < 0) shownEnd = 0;",
            "updateMarqueeSource(full, spoken);",
            "boolean growing = len > lastMarqueeLen;",
            "lastMarqueeLen = len;",
            "advanceMarquee(len, totalChars, spoken, growing);",
            "int start = Math.max(0, shownEnd - totalChars);",
            "if (start > 0 && start < len",
            "&& Character.isLowSurrogate(full.charAt(start))",
            "&& Character.isHighSurrogate(full.charAt(start - 1))) {",
            "start++;",
            "}",
            "int end = Math.min(len, Math.max(start, shownEnd));",
            "String body = full.substring(start, end);",
            "applySplitHalves(buildMarqueeWindow(body, totalChars, shownEnd, len));",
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
        fail("BrowserIslandView.java not found from " + new File("").getAbsolutePath());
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
    public void mainKeepsOnlyTheMarqueeSkeleton() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("renderSplitText must stay small (was 70 lines): " + b.size(), b.size() <= 26);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerPadsOrSplits() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not pad with ideographic spaces", all.contains("append('\\u3000')"));
        assertFalse("main must not cut the halves", all.contains("substring(cut)"));
        assertFalse("main must not toggle label visibility", all.contains("setVisibility("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_VISIBLE, SIG_SOURCE, SIG_WINDOW, SIG_HALVES}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void visibilityHelperHidesWavesAndBars() {
        String b = bodyText(SIG_VISIBLE);
        assertTrue(b.contains("wavesVisibleNow = false;"));
        assertTrue(b.contains("idleStaticNow = false;"));
        assertTrue(b.contains("if (label.getVisibility() != VISIBLE) {"));
        assertTrue(b.contains("if (labelRight != null) labelRight.setVisibility(VISIBLE);"));
        assertTrue(b.contains("bars.setVisibility(GONE);"));
        assertTrue(b.contains("if (barsRight != null) barsRight.setVisibility(GONE);"));
    }

    @Test
    public void sourceHelperKeepsResetConditions() {
        String b = bodyText(SIG_SOURCE);
        assertTrue(b.contains("boolean spokenChanged = spoken"));
        assertTrue(b.contains("&& (lastSpokenSrc == null || !full.equals(lastSpokenSrc));"));
        assertTrue(b.contains("if (spokenChanged) lastSpokenSrc = full;"));
        assertTrue(b.contains("else if (!spoken) lastSpokenSrc = null;"));
        assertTrue(b.contains("|| (!full.startsWith(lastMarqueeSrc) && !lastMarqueeSrc.startsWith(full))) {"));
        assertTrue(b.contains("shownEnd = 0;"));
        assertTrue(b.contains("marqueeInit = false;"));
        assertTrue(b.contains("marqueeFrac = 0f;"));
        assertTrue(b.contains("marqueeDone = false;"));
        assertTrue(b.contains("lastMarqueeSrc = full;"));
    }

    @Test
    public void windowHelperKeepsIdeographicPadding() {
        String b = bodyText(SIG_WINDOW);
        assertTrue(b.contains("int blankBefore = Math.max(0, totalChars - shownEnd);"));
        assertTrue(b.contains("int blankAfter = Math.max(0, shownEnd - len);"));
        assertTrue(b.contains("if (blankBefore == 0 && blankAfter == 0) return body;"));
        assertTrue(b.contains("StringBuilder b = new StringBuilder(totalChars + 2);"));
        assertTrue(b.contains("for (int i = 0; i < blankBefore; i++) b.append('\\u3000');"));
        assertTrue(b.contains("for (int i = 0; i < blankAfter; i++) b.append('\\u3000');"));
        assertTrue(b.contains("return b.toString();"));
    }

    @Test
    public void halvesHelperKeepsSafeCutAndChangeGuards() {
        String b = bodyText(SIG_HALVES);
        assertTrue(b.contains("int cut = Math.max(0, win.length() - charsRight);"));
        assertTrue(b.contains("cut = safeCut(win, cut);"));
        assertTrue(b.contains("String L = win.substring(0, cut);"));
        assertTrue(b.contains("String R = win.substring(cut);"));
        assertTrue(b.contains("if (!L.equals(lastLeft)) {"));
        assertTrue(b.contains("if (labelRight != null && !R.equals(lastRight)) {"));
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
        fail("BrowserIslandView.java not found");
    }
}