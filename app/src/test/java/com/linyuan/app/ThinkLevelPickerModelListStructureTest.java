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
 * 锁住第 260 轮对 ThinkLevelPicker.renderModelList 的拆分：原来 65 行里「清空容器 → 建可滚动清单 →
 * 逐行建行（背景/勾/长名省略）→ 绑点击（同项只收起 / 换模型）→ 挂上容器」连读，
 * 现在单行样式与点击行为各成一个方法。
 *
 * <p>这是选模型的唯一交互面：当前模型必须高亮并带勾、行高 34% 屏高封顶、点当前项只收起不重选、
 * 点别的项要落 `curModel` + `nameTxt` + `src.pick`。任何一处走动都会出现「点了没反应」或「名字没变」。
 */
public class ThinkLevelPickerModelListStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/ThinkLevelPicker.java";

    private static final String SIG = "    private static void renderModelList(Activity act, IntUnaryOperator dp, Theme th, boolean dark,";

    private static final String SIG_ROW = "    private static LinearLayout buildModelRow(Activity act, IntUnaryOperator dp, Theme th, boolean dark,";

    private static final String SIG_CLICK = "    private static void bindModelRowClick(LinearLayout row, boolean on, String mm, String[] curModel,";

    private static final String[] MAIN = {
            "modelBox.removeAllViews();",
            "curRowRef[0] = null;",
            "MaxHeightScrollView msv = new MaxHeightScrollView(act);",
            "msv.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.34f));",
            "LinearLayout mlist = new LinearLayout(act);",
            "mlist.setOrientation(LinearLayout.VERTICAL);",
            "msv.addView(mlist);",
            "for (final String m : modelOpts) {",
            "final String mm = m == null ? \"\" : m.trim();",
            "final boolean on = !curModel[0].isEmpty() && mm.equalsIgnoreCase(curModel[0]);",
            "LinearLayout row = buildModelRow(act, dp, th, dark, mm, on);",
            "LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "rlp.setMargins(0, 0, 0, dp.applyAsInt(6));",
            "mlist.addView(row, rlp);",
            "if (on) curRowRef[0] = row;",
            "bindModelRowClick(row, on, mm, curModel, nameTxt, modelOpen, modelBox, refreshModelName, src);",
            "}",
            "modelBox.addView(msv);",
            "listSvRef[0] = msv;",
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
        fail("ThinkLevelPicker.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyBuildsContainerAndDelegatesRows() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("renderModelList must stay small (was 65 lines): " + b.size(), b.size() <= 28);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesRowsOrHandlesClicks() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build row backgrounds", all.contains("GradientDrawable"));
        assertFalse("main must not size row text", all.contains("setTextSize("));
        assertFalse("main must not draw the check mark", all.contains("\\u2713"));
        assertFalse("main must not assign the click listener", all.contains("setOnClickListener"));
    }

    @Test
    public void helpersFollowTheMainMethodInBuildThenBindOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROW, SIG_CLICK}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rowKeepsSelectedStyleAndEllipsis() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(b.contains("rb.setColor(on ? (dark ? 0x1F4C8DFF : 0xFFE6EEFF)"));
        assertTrue(b.contains(": (dark ? 0xFF1A2233 : 0xFFFBF9F5));"));
        assertTrue(b.contains("rb.setCornerRadius(dp.applyAsInt(11));"));
        assertTrue(b.contains("rb.setStroke(dp.applyAsInt(1), on ? th.accent : th.cardStroke);"));
        assertTrue(b.contains("mt.setTextColor(on ? th.accentBright : th.fg);"));
        assertTrue(b.contains("if (on) mt.setTypeface(null, android.graphics.Typeface.BOLD);"));
        assertTrue(b.contains("mt.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);"));
        assertTrue(b.contains("ck.setText(\"\\u2713\");"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void clickKeepsSameItemCollapseAndSwitch() {
        String b = bodyText(SIG_CLICK);
        assertTrue(b.contains("if (on) {   // 点的就是当前这个：只收起"));
        assertTrue(b.contains("modelOpen[0] = false;"));
        assertTrue(b.contains("modelBox.setVisibility(View.GONE);"));
        assertTrue(b.contains("return;"));
        assertTrue(b.contains("curModel[0] = mm;"));
        assertTrue(b.contains("nameTxt[0] = ModelNames.shortName(mm);"));
        assertTrue(b.contains("if (src != null) src.pick(mm);"));
        assertTrue(b.contains("refreshModelName[0].run();"));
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
        fail("ThinkLevelPicker.java not found");
    }
}