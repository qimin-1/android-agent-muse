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
 * 锁住第 287 轮对 MainActivity.addFoldedSection（9 参重载）的拆分：原来 63 行里「底板 → 头（竖条 + 标题 +
 * 可选尾巴）→ 正文 → 包一层限高滚动 → 点击展开/收起」连读，现在底板、头、正文、点击接线各成一个方法。
 *
 * <p>折叠块是设置页所有分区的统一骨架：圆角 10、10/6 内距、下留 8；头左侧 3×14 竖条 + 标题 12sp 加粗、
 * 可选尾巴前留 6dp；正文 11/12sp、行距 dp(2)×1.15、内距 11/6/0/2、限高 140/200；点标题换 ▴/▾ 并切显隐。
 */
public class MainActivityFoldedSectionStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "                                  View titleRowTail) {";

    private static final String SIG_BOX = "    private LinearLayout buildFoldedBox(int bgColor) {";

    private static final String SIG_HEAD = "    private LinearLayout buildFoldedHead(String title, int accentColor, View titleRowTail,";

    private static final String SIG_BODY = "    private TextView buildFoldedBody(String tag, String bodyText, boolean mono, boolean startCollapsed) {";

    private static final String SIG_TOGGLE = "    private void wireFoldedToggle(View[] clickTarget, TextView body, String title, boolean startCollapsed) {";

    private static final String[] MAIN = {
            "LinearLayout box = buildFoldedBox(bgColor);",
            "final TextView titleView = new TextView(this);",
            "LinearLayout head = buildFoldedHead(title, accentColor, titleRowTail, titleView);",
            "final View[] clickTarget = {titleView};",
            "box.addView(head);",
            "final TextView body = buildFoldedBody(tag, bodyText, mono, startCollapsed);",
            "box.addView(wrapLiveScroll(body, mono ? 140 : 200));",
            "wireFoldedToggle(clickTarget, body, title, startCollapsed);",
            "parent.addView(box);",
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
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheSection() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addFoldedSection must stay small (was 63 lines): " + b.size(), b.size() <= 20);
        assertEquals("folded section statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesTheParts() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not style the box", all.contains("setCornerRadius("));
        assertFalse("main must not style the title", all.contains("Typeface.BOLD"));
        assertFalse("main must not wire the toggle", all.contains("open[0] = !open[0];"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_HEAD, SIG_BODY, SIG_TOGGLE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void boxKeepsPaddingAndMargin() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("bg.setCornerRadius(dp(10));"));
        assertTrue(b.contains("box.setPadding(dp(10), dp(6), dp(10), dp(6));"));
        assertTrue(b.contains("bp.setMargins(0, 0, 0, dp(8));"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void headKeepsBarAndOptionalTail() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("new LinearLayout.LayoutParams(dp(3), dp(14));"));
        assertTrue(b.contains("barLp.setMarginEnd(dp(8));"));
        assertTrue(b.contains("titleView.setTextSize(12);"));
        assertTrue(b.contains("titleView.setTypeface(null, android.graphics.Typeface.BOLD);"));
        assertTrue(b.contains("tailLp.setMarginStart(dp(6));"));
        assertTrue(b.contains("return head;"));
    }

    @Test
    public void bodyKeepsTagAndCollapsedDefault() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("body.setTag(\"sectionBody_\" + tag);"));
        assertTrue(b.contains("body.setTextSize(mono ? 11 : 12);"));
        assertTrue(b.contains("body.setLineSpacing(dp(2), 1.15f);"));
        assertTrue(b.contains("body.setPadding(dp(11), dp(6), 0, dp(2));"));
        assertTrue(b.contains("body.setVisibility(startCollapsed ? View.GONE : View.VISIBLE);"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void toggleKeepsTwoGlyphsAndFlip() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("final boolean[] open = {!startCollapsed};"));
        assertTrue(b.contains("titleView.setText(title + (open[0] ? \"  ▴\" : \"  ▾\"));"));
        assertTrue(b.contains("clickTarget[0].setOnClickListener(v -> {"));
        assertTrue(b.contains("open[0] = !open[0];"));
        assertTrue(b.contains("body.setVisibility(open[0] ? View.VISIBLE : View.GONE);"));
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
        fail("MainActivity.java not found");
    }
}