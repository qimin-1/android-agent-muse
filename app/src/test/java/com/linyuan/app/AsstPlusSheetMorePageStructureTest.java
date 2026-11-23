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
 * 锁住第 274 轮对 AsstPlusSheet.buildMorePage 的拆分：原来 60 行里「整页壳 + 工具轮数整行（标签/输入框/
 * 保存键/回调/占位）」连读，现在整行搬进 {@code buildToolIterRow}，主方法只挂行。
 *
 * <p>「工具轮数」是主对话、助手、定时激活、子智能体共用的唯一上限：输入框 72dp 定宽、只收数字、
 * 保存时夹到 1..9999、非法提示「填个数字」、成功提示要说明「四处都按这个来」。
 * 任何一处走动都会让用户以为改了却没生效，或者把上限填成 0 导致模型一步都跑不了。
 */
public class AsstPlusSheetMorePageStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/AsstPlusSheet.java";

    private static final String SIG = "    private static LinearLayout buildMorePage(Host host, Activity act) {";

    private static final String SIG_ROW = "    private static LinearLayout buildToolIterRow(Host host, Activity act) {";

    private static final String[] MAIN = {
            "final LinearLayout pageMore = new LinearLayout(act);",
            "pageMore.setOrientation(LinearLayout.VERTICAL);",
            "// ---- 第三页：工具轮数 ----",
            "// 感知树 2026-10-20 挪到第二页（原来「主助手」卡的位置），这一页只剩工具轮数。",
            "final LinearLayout iterRow = buildToolIterRow(host, act);",
            "LinearLayout.LayoutParams iterLp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "iterLp.setMargins(0, host.dp(6), 0, 0);",
            "pageMore.addView(iterRow, iterLp);",
            "return pageMore;",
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
        fail("AsstPlusSheet.java not found from " + new File("").getAbsolutePath());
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
    public void pageMainOnlyMountsTheRow() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildMorePage must stay small (was 60 lines): " + b.size(), b.size() <= 14);
        assertEquals("more-page statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void pageMainNoLongerOwnsTheEditor() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the input", all.contains("new EditText("));
        assertFalse("main must not clamp values", all.contains("if (val > 9999)"));
        assertFalse("main must not save iterations", all.contains("applyToolIterations("));
    }

    @Test
    public void rowFollowsThePageInDeclaration() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int row = signatureAt(lines, SIG_ROW);
        assertTrue("buildToolIterRow must follow buildMorePage", row > main);
    }

    @Test
    public void rowKeepsLabelInputAndSave() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("iterLabel.setText(PlusSheetText.toolIterLabel());"));
        assertTrue(b.contains("iterEdit.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);"));
        assertTrue(b.contains("if (val < 1) val = 1;"));
        assertTrue(b.contains("if (val > 9999) val = 9999;"));
        assertTrue(b.contains("host.applyToolIterations(val);"));
    }

    @Test
    public void rowKeepsGeometryAndMessages() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("LinearLayout.LayoutParams ielp = new LinearLayout.LayoutParams(host.dp(72),"));
        assertTrue(b.contains("ielp.setMarginStart(host.dp(8));"));
        assertTrue(b.contains("islp.setMarginStart(host.dp(6));"));
        assertTrue(b.contains("host.toast(PlusSheetText.numberRequired());"));
        assertTrue(b.contains("host.toast(PlusSheetText.toolIterSaved(val));"));
        assertTrue(b.contains("iterRow.addView(iterSpacer, new LinearLayout.LayoutParams(0, 1, 1f));"));
        assertTrue(b.contains("return iterRow;"));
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
        fail("AsstPlusSheet.java not found");
    }
}