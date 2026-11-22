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
 * 锁住第 315 轮对 GmPlanPanel.showPlanDetail 的拆分：原来 58 行把「弹窗盒、标题、来源说明、三个按钮行、接上
 * 点击后 show」串在一起，现在盒/标题/说明/按钮行各成一个方法，主方法只做组装与接线。
 *
 * <p>详情弹窗契约：盒用 surface 底 + 圆角 dp(20) + dp(1) 边框、内边距 16/16/16/12；标题带 📄 前缀且空标题回退
 * 「实施方案」；来源说明按 modelName 分三种（全部对话原文 / 文档 / 大模型提炼），并附字数与「已保存为 TXT」；
 * 按钮行右对齐，关闭、保存为 TXT、发送文件三个按钮依次 dp(8) 间隔，发送文件用次级底色。
 */
public class GmPlanPanelDetailStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmPlanPanel.java";

    private static final String SIG = "   void showPlanDetail(final AppDatabase.GmDoc d) {";

    private static final String SIG_BOX = "   private LinearLayout buildDetailBox() {";

    private static final String SIG_HEAD = "   private void addDetailHeader(LinearLayout box, AppDatabase.GmDoc d) {";

    private static final String SIG_META = "   private void addDetailMeta(LinearLayout box, AppDatabase.GmDoc d) {";

    private static final String SIG_BTN = "   private Button[] buildDetailButtons(LinearLayout box) {";

    private static final String[] MAIN = {
            "final Dialog dlg = new Dialog(this.activity);",
            "final LinearLayout box = buildDetailBox();",
            "addDetailHeader(box, d);",
            "addDetailMeta(box, d);",
            "Button[] buttons = buildDetailButtons(box);",
            "Button close = buttons[0];",
            "Button save = buttons[1];",
            "Button shareFile = buttons[2];",
            "final Dialog fdlg = this.showDialogWide(box);",
            "close.setOnClickListener((v) -> fdlg.dismiss());",
            "save.setOnClickListener((v) -> this.savePlanToFile(d, fdlg));",
            "shareFile.setOnClickListener((v) -> this.sharePlanFile(d));",
            "fdlg.show();",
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
        fail("GmPlanPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesAndWires() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showPlanDetail must stay small (was 58 lines): " + b.size(), b.size() <= 22);
        assertEquals("plan detail statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsWidgets() {
        String all = bodyText(SIG);
        assertFalse("main must not style the box", all.contains("GradientDrawable"));
        assertFalse("main must not build text views", all.contains("new TextView("));
        assertFalse("main must not build buttons", all.contains("primaryButton("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_HEAD, SIG_META, SIG_BTN}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void boxKeepsSurfaceStyle() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("box.setOrientation(1);"));
        assertTrue(b.contains("bg.setColor(this.col(color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius((float)this.dp(20));"));
        assertTrue(b.contains("bg.setStroke(this.dp(1), this.col(color.border));"));
        assertTrue(b.contains("box.setPadding(this.dp(16), this.dp(16), this.dp(16), this.dp(12));"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void headerKeepsTitleFallback() {
        String b = bodyText(SIG_HEAD);
        assertTrue(b.contains("h.setText(\"\\ud83d\\udcc4 \" + (d.title == null ? \"实施方案\" : d.title));"));
        assertTrue(b.contains("h.setTextColor(this.col(color.text));"));
        assertTrue(b.contains("h.setTextSize(15.0F);"));
        assertTrue(b.contains("h.setTypeface((Typeface)null, 1);"));
        assertTrue(b.contains("box.addView(h);"));
    }

    @Test
    public void metaKeepsThreeKinds() {
        String b = bodyText(SIG_META);
        assertTrue(b.contains("String mn = d.modelName == null ? \"\" : d.modelName.trim();"));
        assertTrue(b.contains("if (\"全量对话原文\".equals(mn)) kind = \"全部对话原文（不调模型，逐条发言）\";"));
        assertTrue(b.contains("else if (mn.isEmpty()) kind = \"文档\";"));
        assertTrue(b.contains("else kind = \"大模型提炼的实施方案 · 模型：\" + mn;"));
        assertTrue(b.contains("meta.setText(kind + \" · \" + d.contentLength + \" 字\\n\""));
        assertTrue(b.contains("+ \"已保存为 TXT（手机 Download）。\");"));
        assertTrue(b.contains("box.addView(meta);"));
    }

    @Test
    public void buttonsKeepOrderAndReturn() {
        String b = bodyText(SIG_BTN);
        assertTrue(b.contains("row1.setGravity(8388613);"));
        assertTrue(b.contains("r1lp.setMargins(0, this.dp(12), 0, 0);"));
        assertTrue(b.contains("Button close = this.ghostButton(GmShellText.closeLabel());"));
        assertTrue(b.contains("Button save = this.primaryButton(\"保存为 TXT\", this.col(color.onAccent));"));
        assertTrue(b.contains("Button shareFile = this.primaryButton(\"发送文件\", this.col(color.onAccent));"));
        assertTrue(b.contains("shareFile.setBackgroundResource(drawable.btn_secondary);"));
        assertTrue(b.contains("shareFile.setTextColor(this.col(color.accent));"));
        assertTrue(b.contains("c2.setMarginStart(this.dp(8));"));
        assertTrue(b.contains("c3.setMarginStart(this.dp(8));"));
        assertTrue(b.contains("box.addView(row1);"));
        assertTrue(b.contains("return new Button[]{close, save, shareFile};"));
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
        fail("GmPlanPanel.java not found");
    }
}