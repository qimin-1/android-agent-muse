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
 * 锁住第 288 轮对 renderPlusWebLinks 的拆分，以及 r638 的外提：空状态、单行网页、
 * 页尾提示现在在 ui/PlusWebLinksPage，主方法仍只负责「读库 → 空状态 → 每行 → 刷新登录行」。
 *
 * <p>「我做的网页」是＋面板第三页：空列表必须给一句「发给助手就能加」的空状态并照旧刷新登录行（2026-10-20
 * 修过的空白按钮问题）；每行单行截断、点开内置浏览器、长按改名/删除；页尾一行操作提示。
 */
public class MainActivityWebLinksStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/PlusWebLinksPage.java";

    private static final String SIG = "    public void renderPlusWebLinks() {";

    private static final String SIG_EMPTY = "    private void addWebLinksEmptyHint(LinearLayout host) {";

    private static final String SIG_ROW = "    private TextView buildWebLinkRow(final AppDatabase.WebLink w) {";

    private static final String SIG_FOOT = "    private void addWebLinksFooterHint(LinearLayout host) {";

    private static final String[] MAIN = {
            "LinearLayout host = plusWebLinksHost;",
            "if (host == null) {",
            "return;",
            "}",
            "host.removeAllViews();",
            "java.util.List<AppDatabase.WebLink> list = new java.util.ArrayList<>();",
            "try {",
            "list = this.host.db().listWebLinks();",
            "} catch (Throwable ignored) { }",
            "if (list.isEmpty()) {",
            "addWebLinksEmptyHint(host);",
            "// 空列表也要刷新这一行，否则底部只剩一条没有文字的空白按钮（2026-10-20 修）。",
            "refreshLoginMgmtRow();",
            "return;",
            "}",
            "for (final AppDatabase.WebLink w : list) {",
            "host.addView(buildWebLinkRow(w));",
            "}",
            "refreshLoginMgmtRow();",
            "addWebLinksFooterHint(host);",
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
        fail("PlusWebLinksPage.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDrivesThePage() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("renderPlusWebLinks must stay small (was 55 lines): " + b.size(), b.size() <= 30);
        assertEquals("web links statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTextViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build rows", all.contains("new TextView(this)"));
        assertFalse("main must not set ellipsize", all.contains("TruncateAt"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_EMPTY, SIG_ROW, SIG_FOOT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void emptyHintKeepsCopyAndStyle() {
        String b = bodyText(SIG_EMPTY);
        assertTrue(b.contains("empty.setText(WebLinkText.emptyHint());"));
        assertTrue(b.contains("empty.setTextColor(this.host.col(R.color.muted));"));
        assertTrue(b.contains("empty.setTextSize(11.5F);"));
        assertTrue(b.contains("empty.setLineSpacing(this.host.dp(3), 1.0F);"));
        assertTrue(b.contains("empty.setPadding(this.host.dp(10), this.host.dp(10), "
                + "this.host.dp(10), this.host.dp(10));"));
    }

    @Test
    public void rowKeepsStyleAndBothGestures() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setText(WebLinkText.row(w.title));"));
        assertTrue(b.contains("row.setTextSize(12.5F);"));
        assertTrue(b.contains("row.setSingleLine(true);"));
        assertTrue(b.contains("row.setEllipsize(android.text.TextUtils.TruncateAt.END);"));
        assertTrue(b.contains("row.setBackgroundResource(R.drawable.btn_secondary);"));
        assertTrue(b.contains("rlp.setMargins(0, 0, 0, host.dp(6));"));
        assertTrue(b.contains("host.hidePlusPanel();"));
        assertTrue(b.contains("host.openWebLink(w.url);"));
        assertTrue(b.contains("showWebLinkActions(w);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void footerHintKeepsCopy() {
        String b = bodyText(SIG_FOOT);
        assertTrue(b.contains("hint.setText(WebLinkText.footerHint());"));
        assertTrue(b.contains("hint.setTextColor(this.host.col(R.color.faint));"));
        assertTrue(b.contains("hint.setTextSize(10);"));
        assertTrue(b.contains("hint.setGravity(android.view.Gravity.CENTER);"));
        assertTrue(b.contains("hint.setPadding(0, this.host.dp(2), 0, this.host.dp(4));"));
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
        fail("PlusWebLinksPage.java not found");
    }
}