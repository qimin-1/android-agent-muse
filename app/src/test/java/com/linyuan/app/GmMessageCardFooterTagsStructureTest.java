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
 * 锁住第 304 轮对 GmMessageCard.addMessageFooterTags 的拆分：原来 57 行把「联网查证 / tok/s / 调用工具」
 * 三个标签的建法都内联在同一行里，现在各成一个方法，主方法只负责判断与排布。
 *
 * <p>标签契约：联网与工具标签同色（searchAccent、橙底 0x18E8791A、圆角 dp(6)）；tok/s 只在 completionTokens
 * 与 genMs 都有效且 > 0.05 秒时出现，向上取整；三者之间用 1 权重空白撑开，工具标签只在「用了工具但没联网」时出现。
 */
public class GmMessageCardFooterTagsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmMessageCard.java";

    private static final String SIG =
            "   private void addMessageFooterTags(LinearLayout footer, AppDatabase.GmMessage m, String toolLog, boolean usedWeb, boolean usedTool) {";

    private static final String SIG_WEB = "   private void addWebTag(LinearLayout rowA) {";

    private static final String SIG_TPS = "   private void addTpsTag(LinearLayout rowA, AppDatabase.GmMessage m) {";

    private static final String SIG_TOOL = "   private void addToolTag(LinearLayout rowA) {";

    private static final String[] MAIN = {
            "boolean hasTps = m.completionTokens > 0 && m.genMs > 0L;",
            "boolean showToolTag = usedTool && !usedWeb;",
            "if (usedWeb || hasTps || showToolTag) {",
            "LinearLayout rowA = new LinearLayout(this.activity);",
            "rowA.setOrientation(0);",
            "rowA.setGravity(16);",
            "if (usedWeb) addWebTag(rowA);",
            "if (hasTps) addTpsTag(rowA, m);",
            "rowA.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));",
            "if (showToolTag) addToolTag(rowA);",
            "footer.addView(rowA, new LinearLayout.LayoutParams(-1, -2));",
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
    public void mainOnlyArrangesTags() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addMessageFooterTags must stay small (was 57 lines): " + b.size(), b.size() <= 16);
        assertEquals("footer tags statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTagViews() {
        String all = bodyText(SIG);
        assertFalse("main must not build tag text views", all.contains("new TextView("));
        assertFalse("main must not build tag backgrounds", all.contains("new GradientDrawable()"));
        assertFalse("main must not compute tps", all.contains("Math.round("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_WEB, SIG_TPS, SIG_TOOL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void webAndToolKeepSharedStyle() {
        String web = bodyText(SIG_WEB);
        assertTrue(web.contains("webTag.setTextColor(this.col(color.searchAccent));"));
        assertTrue(web.contains("wbg.setColor(0x18E8791A);"));
        assertTrue(web.contains("wbg.setCornerRadius((float)this.dp(6));"));
        assertTrue(web.contains("webTag.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));"));
        assertTrue(web.contains("rowA.addView(webTag);"));
        String tool = bodyText(SIG_TOOL);
        assertTrue(tool.contains("toolTag.setTextColor(this.col(color.searchAccent));"));
        assertTrue(tool.contains("ttbg.setColor(0x18E8791A);"));
        assertTrue(tool.contains("ttbg.setCornerRadius((float)this.dp(6));"));
        assertTrue(tool.contains("rowA.addView(toolTag);"));
    }

    @Test
    public void tpsKeepsGuardAndRounding() {
        String b = bodyText(SIG_TPS);
        assertTrue(b.contains("double secs = m.genMs / 1000.0;"));
        assertTrue(b.contains("int tps = (m.completionTokens > 0 && secs > 0.05)"));
        assertTrue(b.contains("? (int) Math.round(m.completionTokens / secs) : 0;"));
        assertTrue(b.contains("if (tps > 0) {"));
        assertTrue(b.contains("tp.setText(\"\\u26a1 \" + tps + \" tok/s\");"));
        assertTrue(b.contains("tpb.setStroke(this.dp(1), this.col(color.border));"));
        assertTrue(b.contains("tlp2.setMarginStart(this.dp(5));"));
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