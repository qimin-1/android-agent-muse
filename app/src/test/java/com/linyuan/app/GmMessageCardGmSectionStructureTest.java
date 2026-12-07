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
 * 锁住第 298 轮对 GmMessageCard.addGmSection 的拆分：原来 68 行里同时做「搭底色容器、搭标题行、渲染正文、
 * 套限高滚动、挂展开/收起」，现在主方法只做组装，五段各成一个方法。
 *
 * <p>折叠小节的行为契约：标题色条与文字同色、默认收起箭头 ▾；正文 Markdown 渲染、等宽时 11sp 且限高 120dp，
 * 否则 12sp 且 200dp；高度变化时自动滚到底但不打扰正在触摸的用户；展开状态记在 expandedSections 里。
 */
public class GmMessageCardGmSectionStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmMessageSections.java";

    private static final String SIG =
            "   LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor, int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag) {";

    private static final String SIG_BOX = "   private LinearLayout buildSectionBox(int bgColor) {";

    private static final String SIG_HEAD = "   private GmSectionHead buildSectionHead(LinearLayout box, String title, int accentColor) {";

    private static final String SIG_BODY = "   private void buildSectionBody(TextView body, String bodyText, boolean mono) {";

    private static final String SIG_SCROLL = "   private NestedLimitScrollView buildSectionScroll(LinearLayout box, TextView body, boolean mono) {";

    private static final String SIG_TOGGLE = "   private void wireSectionToggle(GmSectionHead sh, NestedLimitScrollView sv, String title, String skey,";

    private static final String[] MAIN = {
            "LinearLayout wrap = new LinearLayout(c.activity());",
            "wrap.setOrientation(LinearLayout.VERTICAL);",
            "LinearLayout box = buildSectionBox(bgColor);",
            "wrap.addView(box);",
            "GmSectionHead sh = buildSectionHead(box, title, accentColor);",
            "TextView body = new TextView(c.activity());",
            "buildSectionBody(body, bodyText, mono);",
            "NestedLimitScrollView sv = buildSectionScroll(box, body, mono);",
            "final String skey = (msgId > 0L && sectionTag != null) ? GroupChatRules.sectionKey(msgId, sectionTag) : null;",
            "wireSectionToggle(sh, sv, title, skey, startCollapsed);",
            "LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);",
            "wlp.setMargins(0, c.dp(6), 0, 0);",
            "parent.addView(wrap, wlp);",
            "return wrap;",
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
        fail("GmMessageCard.java not found from " + new File("").getAbsolutePath());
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
        assertTrue("addGmSection must stay small (was 68 lines): " + b.size(), b.size() <= 20);
        assertEquals("gm section statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerRendersOrToggles() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not render markdown", all.contains("MarkdownRenderer"));
        assertFalse("main must not wire the toggle", all.contains("setOnClickListener("));
        assertFalse("main must not touch remembered state", all.contains("expandedSections()"));
        assertFalse("main must not size the scroller", all.contains("setMaxHeightPx("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_HEAD, SIG_BODY, SIG_SCROLL, SIG_TOGGLE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void boxAndHeadKeepStyle() {
        String box = bodyText(SIG_BOX);
        assertTrue(box.contains("bg.setColor(bgColor);"));
        assertTrue(box.contains("bg.setCornerRadius((float) c.dp(10));"));
        assertTrue(box.contains("box.setPadding(c.dp(10), c.dp(6), c.dp(10), c.dp(6));"));
        assertTrue(box.contains("return box;"));
        String head = bodyText(SIG_HEAD);
        assertTrue(head.contains("head.setGravity(android.view.Gravity.CENTER_VERTICAL);"));
        assertTrue(head.contains("bar.setBackgroundColor(accentColor);"));
        assertTrue(head.contains("new LinearLayout.LayoutParams(c.dp(3), c.dp(14));"));
        assertTrue(head.contains("barLp.setMarginEnd(c.dp(8));"));
        assertTrue(head.contains("titleView.setText(title + \"  ▾\");"));
        assertTrue(head.contains("titleView.setTextSize(12.0F);"));
        assertTrue(head.contains("return new GmSectionHead(head, titleView);"));
    }

    @Test
    public void bodyAndScrollKeepCaps() {
        String body = bodyText(SIG_BODY);
        assertTrue(body.contains("body.setText(MarkdownRenderer.render(bodyText, c.col(color.text2),"));
        assertTrue(body.contains("c.col(color.muted), c.col(color.accent), mono));"));
        assertTrue(body.contains("body.setTextSize(mono ? 11.0F : 12.0F);"));
        assertTrue(body.contains("body.setLineSpacing((float) c.dp(2), 1.15F);"));
        assertTrue(body.contains("body.setPadding(c.dp(11), c.dp(6), 0, c.dp(2));"));
        String sv = bodyText(SIG_SCROLL);
        assertTrue(sv.contains("sv.setMaxHeightPx(c.dp(mono ? 120 : 200));"));
        assertTrue(sv.contains("if (!sv.isUserTouching()) {"));
        assertTrue(sv.contains("sv.fullScroll(130);"));
        assertTrue(sv.contains("box.addView(sv);"));
        assertTrue(sv.contains("return sv;"));
    }

    @Test
    public void toggleKeepsRememberedState() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("boolean openNow = (skey != null && c.host().expandedSections().contains(skey)) ? true : !startCollapsed;"));
        assertTrue(b.contains("sv.setVisibility(open[0] ? View.VISIBLE : View.GONE);"));
        assertTrue(b.contains("sh.title.setText(title + (open[0] ? \"  ▴\" : \"  ▾\"));"));
        assertTrue(b.contains("c.host().expandedSections().add(skey);"));
        assertTrue(b.contains("c.host().expandedSections().remove(skey);"));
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
        fail("GmMessageCard.java not found");
    }
}