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
 * 锁住第 242 轮对 DocsPanel.showDocContent 的拆分：原来 73 行里「弹窗外壳 → 标题 → 滚动正文 →
 * 复制/关闭按钮行 → 窗口参数与显示」连写，现在主方法只剩六步装配。
 *
 * <p>文档全文弹窗是知识库/日记/群文档的唯一阅读入口：正文必须可选中并占屏高 62%、复制按钮要写剪贴板
 * 并提示、关闭按钮只 dismiss、窗口宽度 92% 且高度自适应。任何一处走动都会让长文阅读体验退化。
 */
public class DocsPanelShowDocContentStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DocsPanel.java";

    private static final String SIG = "    private void showDocContent(final String icon, final String title, final String text) {";

    private static final String SIG_ROOT = "    private LinearLayout buildDocDialogRoot() {";

    private static final String SIG_TITLE = "    private TextView buildDocTitle(String icon, String title) {";

    private static final String SIG_BODY = "    private android.widget.ScrollView buildDocScrollBody(String text) {";

    private static final String SIG_ROW = "    private LinearLayout buildDocDialogButtonRow(final android.app.Dialog d, final String text) {";

    private static final String SIG_SHOW = "    private void showDocDialog(android.app.Dialog d, LinearLayout root) {";

    private static final String[] MAIN = {
            "final android.app.Dialog d = new android.app.Dialog(this);",
            "LinearLayout root = buildDocDialogRoot();",
            "root.addView(buildDocTitle(icon, title));",
            "root.addView(buildDocScrollBody(text));",
            "root.addView(buildDocDialogButtonRow(d, text));",
            "showDocDialog(d, root);",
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
    public void mainOnlyAssemblesSixSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDocContent must stay small (was 73 lines): " + b.size(), b.size() <= 10);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the background", all.contains("GradientDrawable"));
        assertFalse("main must not build buttons", all.contains("ghostBtn("));
        assertFalse("main must not touch the window", all.contains("getWindow()"));
        assertFalse("main must not read screen height", all.contains("heightPixels"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROOT, SIG_TITLE, SIG_BODY, SIG_ROW, SIG_SHOW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rootKeepsRoundedSurface() {
        String b = bodyText(SIG_ROOT);
        assertTrue(b.contains("root.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("bg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(host.dp(18));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));"));
        assertTrue(b.contains("return root;"));
    }

    @Test
    public void titleKeepsSingleLineBold() {
        String b = bodyText(SIG_TITLE);
        assertTrue(b.contains("t.setText(icon + \" \" + title);"));
        assertTrue(b.contains("t.setTextSize(15);"));
        assertTrue(b.contains("t.setTextColor(host.col(R.color.text));"));
        assertTrue(b.contains("t.setTypeface(null, android.graphics.Typeface.BOLD);"));
        assertTrue(b.contains("t.setSingleLine(true);"));
        assertTrue(b.contains("t.setEllipsize(android.text.TextUtils.TruncateAt.END);"));
    }

    @Test
    public void bodyKeepsSelectableAndSixtyTwoPercent() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("body.setText(text == null ? \"\" : text);"));
        assertTrue(b.contains("body.setLineSpacing(host.dp(3), 1.15f);"));
        assertTrue(b.contains("body.setTextIsSelectable(true);"));
        assertTrue(b.contains("body.setBackgroundResource(R.drawable.bg_edit);"));
        assertTrue(b.contains("float h = act.getResources().getDisplayMetrics().heightPixels;"));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, (int) (h * 0.62f));"));
        assertTrue(b.contains("slp.setMargins(0, host.dp(8), 0, 0);"));
        assertTrue(b.contains("sv.setLayoutParams(slp);"));
        assertTrue(b.contains("return sv;"));
    }

    @Test
    public void rowKeepsCopyAndClose() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(android.view.Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, host.dp(10), 0, 0);"));
        assertTrue(b.contains("Button copy = ghostBtn(DocsText.copyAll());"));
        assertTrue(b.contains("cm.setPrimaryClip(android.content.ClipData.newPlainText(\"doc\","));
        assertTrue(b.contains("host.toast(DocsText.copiedAll());"));
        assertTrue(b.contains("row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));"));
        assertTrue(b.contains("Button close = ghostBtn(CommonLabels.close());"));
        assertTrue(b.contains("close.setOnClickListener(v -> d.dismiss());"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void showKeepsTransparentWindowAndWidth() {
        String b = bodyText(SIG_SHOW);
        assertTrue(b.contains("d.setContentView(root);"));
        assertTrue(b.contains("d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));"));
        assertTrue(b.contains("lp.width = host.dialogWidthPx(0.92F);"));
        assertTrue(b.contains("lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;"));
        assertTrue(b.contains("d.getWindow().setAttributes(lp);"));
        assertTrue(b.contains("d.show();"));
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