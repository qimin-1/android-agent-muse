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
 * 锁住第 273 轮对 DocsPanel.buildGmDocGroup 的拆分：原来 60 行里「分组壳 → 头部（箭头/群名/份数 + 折叠
 * 监听）→ 未展开即返回 → 展开后逐张卡片」，现在头部与卡片列表各成一个方法。
 *
 * <p>群聊文档按会话分组：点击整头像要切换折叠并重绘、箭头 ▾/▸ 要跟着折叠状态、群名空要显示「未命名群聊」、
 * 份数固定「N 份」、卡片左缩 10dp 上留 8dp。任何一处走动都会出现「点了没反应」或「箭头和内容对不上」。
 */
public class DocsPanelGmDocGroupStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DocsExtraViews.java";

    private static final String SIG = "    private View buildGmDocGroup(final AppDatabase.GmDocGroup g) {";

    private static final String SIG_HEAD = "    private View buildGmDocGroupHead(final AppDatabase.GmDocGroup g, boolean expanded) {";

    private static final String SIG_CARDS = "    private void addGmDocCards(LinearLayout box, AppDatabase.GmDocGroup g) {";

    private static final String[] MAIN = {
            "final boolean expanded = p.expandedRooms().contains(g.roomId);",
            "LinearLayout box = new LinearLayout(p);",
            "box.setOrientation(LinearLayout.VERTICAL);",
            "LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "blp.setMargins(0, 0, 0, p.host.dp(10));",
            "box.setLayoutParams(blp);",
            "box.addView(buildGmDocGroupHead(g, expanded), new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));",
            "if (!expanded) {",
            "return box;",
            "}",
            "addGmDocCards(box, g);",
            "return box;",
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
        fail("DocsPanel.java not found from " + new File("").getAbsolutePath());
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
    public void groupMainOnlyShellAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildGmDocGroup must stay small (was 60 lines): " + b.size(), b.size() <= 18);
        assertEquals("group statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void groupMainNoLongerBuildsHeadOrCards() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the head texts", all.contains("箭头") && all.contains("TextView arrow"));
        assertFalse("main must not set the group title", all.contains("未命名群聊"));
        assertFalse("main must not loop cards", all.contains("buildGmDocCard("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_HEAD, SIG_CARDS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void headKeepsToggleAndLabels() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("head.setBackgroundResource(R.drawable.bg_panel);"));
        assertTrue(b.contains("head.setPadding(p.host.dp(12), p.host.dp(11), p.host.dp(12), p.host.dp(11));"));
        assertTrue(b.contains("head.setClickable(true);"));
        assertTrue(b.contains("Set<Long> expandedRooms = p.expandedRooms();"));
        assertTrue(b.contains("if (expandedRooms.contains(g.roomId)) {"));
        assertTrue(b.contains("expandedRooms.remove(g.roomId);"));
        assertTrue(b.contains("expandedRooms.add(g.roomId);"));
        assertTrue(b.contains("p.renderDocsUi();"));
        assertTrue(b.contains("arrow.setText(expanded ? DocsText.collapseGlyph() : DocsText.expandGlyph());"));
        assertTrue(b.contains("name.setText(DocsText.groupTitle(DocsPanel.isBlank(g.roomTitle) ? DocsText.unnamedRoom() : g.roomTitle));"));
        assertTrue(b.contains("nlp.setMargins(p.host.dp(8), 0, p.host.dp(8), 0);"));
        assertTrue(b.contains("count.setText(DocsText.groupCount(g.docs.size()));"));
        assertTrue(b.contains("return head;"));
    }

    @Test
    public void cardsKeepIndent() {
        String b = bodyText(SIG_CARDS);
        assertTrue(b.contains("for (AppDatabase.GmDoc d : g.docs) {"));
        assertTrue(b.contains("dlp.setMargins(p.host.dp(10), p.host.dp(8), 0, 0);"));
        assertTrue(b.contains("View c = buildGmDocCard(d);"));
        assertTrue(b.contains("c.setLayoutParams(dlp);"));
        assertTrue(b.contains("box.addView(c);"));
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
        fail("DocsPanel.java not found");
    }
}