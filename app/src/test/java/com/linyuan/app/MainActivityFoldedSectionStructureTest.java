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
 * 锁住折叠块的拆分：MainActivity 只保留两个一行委托，底板/头/正文/点击接线在
 * ui/FoldedSectionBuilder 里各成一个方法，且尺寸、颜色、行距与 ▴/▾ 行为逐字不变。
 */
public class MainActivityFoldedSectionStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/FoldedSectionBuilder.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String[] SIG = {
            "    public void add(LinearLayout parent, String tag, String title, String bodyText,",
            "                    int accentColor, int bgColor, boolean startCollapsed, boolean mono,",
            "                    View titleRowTail) {",
    };

    private static final String[] MAIN_SIG = {
            "    void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,",
            "                                  int accentColor, int bgColor, boolean startCollapsed, boolean mono,",
            "                                  View titleRowTail) {",
    };

    private static final String SIG_BOX = "    private LinearLayout buildBox(int bgColor) {";

    private static final String SIG_HEAD = "    private LinearLayout buildHead(String title, int accentColor, View titleRowTail,";

    private static final String SIG_BODY = "    private TextView buildBody(String tag, String bodyText, boolean mono, boolean startCollapsed) {";

    private static final String SIG_TOGGLE = "    private void wireToggle(View[] clickTarget, TextView body, String title, boolean startCollapsed) {";

    private static final String[] MAIN = {
            "LinearLayout box = buildBox(bgColor);",
            "final TextView titleView = new TextView(activity);",
            "LinearLayout head = buildHead(title, accentColor, titleRowTail, titleView);",
            "final View[] clickTarget = {titleView};",
            "box.addView(head);",
            "final TextView body = buildBody(tag, bodyText, mono, startCollapsed);",
            "box.addView(host.wrapLiveScroll(body, mono ? 140 : 200));",
            "wireToggle(clickTarget, body, title, startCollapsed);",
            "parent.addView(box);",
    };

    private static List<String> cache;

    private static List<String> mainCache;

    private static synchronized List<String> sourceLines() {
        if (cache == null) {
            cache = readLines(find(REL));
        }
        return cache;
    }

    private static synchronized List<String> mainLines() {
        if (mainCache == null) {
            mainCache = readLines(find(MAIN_REL));
        }
        return mainCache;
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                return f;
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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
                if (hit >= 0) {
                    fail("signature appears more than once: " + sig.trim());
                }
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        outer:
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            for (int j = 0; j < sig.length; j++) {
                if (!lines.get(i + j).equals(sig[j])) {
                    continue outer;
                }
            }
            if (hit >= 0) {
                fail("signature appears more than once: " + sig[0].trim());
            }
            hit = i;
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) {
            open++;
        }
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) {
                return lines.subList(open + 1, j);
            }
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) {
            if (!l.trim().isEmpty()) {
                out.add(l.trim());
            }
        }
        return out;
    }

    private static String bodyText(List<String> lines, String[] sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static String bodyText(List<String> lines, String sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void builderOnlyAssemblesTheSection() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("add() must stay small: " + b.size(), b.size() <= 20);
        assertEquals("folded section statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainDelegatesBothOverloadsToBuilder() {
        List<String> b = bodyAt(mainLines(), signatureAt(mainLines(), MAIN_SIG));
        assertEquals(Arrays.asList(
                "foldedSections().add(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono, titleRowTail);"),
                statements(b));
        String all = String.join("\n", b);
        assertFalse(all.contains("buildBox("));
        assertFalse(all.contains("new TextView("));
    }

    @Test
    public void builderOwnsTheStylingAndToggle() {
        String all = String.join("\n", sourceLines());
        assertTrue(all.contains("setCornerRadius("));
        assertTrue(all.contains("Typeface.BOLD"));
        assertTrue(all.contains("open[0] = !open[0];"));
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
        String b = bodyText(sourceLines(), SIG_BOX);
        assertTrue(b.contains("bg.setCornerRadius(host.dp(10));"));
        assertTrue(b.contains("box.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));"));
        assertTrue(b.contains("bp.setMargins(0, 0, 0, host.dp(8));"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void headKeepsBarAndOptionalTail() {
        String b = bodyText(sourceLines(), SIG_HEAD);
        assertTrue(b.contains("new LinearLayout.LayoutParams(host.dp(3), host.dp(14));"));
        assertTrue(b.contains("barLp.setMarginEnd(host.dp(8));"));
        assertTrue(b.contains("titleView.setTextSize(12);"));
        assertTrue(b.contains("titleView.setTypeface(null, Typeface.BOLD);"));
        assertTrue(b.contains("tailLp.setMarginStart(host.dp(6));"));
        assertTrue(b.contains("return head;"));
    }

    @Test
    public void bodyKeepsTagAndCollapsedDefault() {
        String b = bodyText(sourceLines(), SIG_BODY);
        assertTrue(b.contains("body.setTag(\"sectionBody_\" + tag);"));
        assertTrue(b.contains("body.setTextColor(host.col(R.color.text2));"));
        assertTrue(b.contains("body.setTextSize(mono ? 11 : 12);"));
        assertTrue(b.contains("body.setLineSpacing(host.dp(2), 1.15f);"));
        assertTrue(b.contains("body.setPadding(host.dp(11), host.dp(6), 0, host.dp(2));"));
        assertTrue(b.contains("body.setVisibility(startCollapsed ? View.GONE : View.VISIBLE);"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void toggleKeepsTwoGlyphsAndFlip() {
        String b = bodyText(sourceLines(), SIG_TOGGLE);
        assertTrue(b.contains("final boolean[] open = {!startCollapsed};"));
        assertTrue(b.contains("titleView.setText(title + (open[0] ? \"  ▴\" : \"  ▾\"));"));
        assertTrue(b.contains("clickTarget[0].setOnClickListener(v -> {"));
        assertTrue(b.contains("open[0] = !open[0];"));
        assertTrue(b.contains("body.setVisibility(open[0] ? View.VISIBLE : View.GONE);"));
    }

    @Test
    public void filesKeepConsistentLineEndings() {
        assertConsistentLineEndings(find(REL));
        assertConsistentLineEndings(find(MAIN_REL));
    }

    private static void assertConsistentLineEndings(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            int crlf = text.split("\r\n", -1).length - 1;
            int lf = text.split("\n", -1).length - 1;
            if (crlf > 0) {
                assertEquals("no bare LF lines allowed when CRLF is used: " + f.getName(), crlf, lf);
            } else {
                assertEquals("no stray CR when LF is used: " + f.getName(), 0,
                        text.split("\r", -1).length - 1);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}