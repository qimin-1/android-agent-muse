package com.linyuan.app.ui;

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
 * 锁住 r613：设置页折叠段的限高包装从 MainActivity 外提到 {@code ui/CollapseContentWrapper}。
 * 关键行为：已包过原样返回、插回原父容器同一位置、背景/内边距/高度跟着搬、上限是屏高 62%
 * 且不低于 360dp、任何异常都退回原 View。
 */
public class CollapseContentWrapperStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/CollapseContentWrapper.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String WRAP = "    public static View wrap(Context ctx, View content) {";

    private static final String ACTIVITY_METHOD = "    View wrapCollapseContent(View content) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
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
    public void alreadyWrappedOrNonGroupParentIsReturnedAsIs() {
        String b = bodyText(WRAP);
        assertTrue(b.contains("if (content == null) {"));
        assertTrue(b.contains("if (\"wrapped\".equals(content.getTag())) {"));
        assertTrue(b.contains("return (p instanceof NestedLimitScrollView) ? p : content;"));
        assertTrue(b.contains("if (!(parent instanceof ViewGroup)) {"));
        assertTrue(b.contains("return content;"));
    }

    @Test
    public void wrapperReusesTheOriginalSlotAndAppearance() {
        String b = bodyText(WRAP);
        assertTrue(b.contains("int idx = vg.indexOfChild(content);"));
        assertTrue(b.contains("ViewGroup.LayoutParams slotLp = content.getLayoutParams();"));
        assertTrue(b.contains("if (!(slotLp instanceof LinearLayout.LayoutParams)) {"));
        assertTrue(b.contains("vg.removeViewAt(idx);"));
        assertTrue(b.contains("sv.setBackground(content.getBackground());"));
        assertTrue(b.contains("content.setBackground(null);"));
        assertTrue(b.contains("content.setPadding(0, 0, 0, 0);"));
        assertTrue(b.contains("sv.setElevation(content.getElevation());"));
        assertTrue(b.contains("content.setElevation(0F);"));
        assertTrue(b.contains("vg.addView(sv, idx, slotLp);"));
        assertTrue(b.contains("content.setTag(\"wrapped\");"));
        assertTrue(b.contains("return sv;"));
    }

    @Test
    public void heightCapIsSixtyTwoPercentWithThreeSixtyDpFloor() {
        String b = bodyText(WRAP);
        assertTrue(b.contains("Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.62F)"));
        assertTrue(b.contains("Math.max(maxH, Math.round(360 * ctx.getResources().getDisplayMetrics().density))"));
        assertTrue(b.contains("sv.setMaxHeightPx(maxH);"));
        assertTrue(b.contains("NestedLimitScrollView sv = new NestedLimitScrollView(ctx);"));
    }

    @Test
    public void anyFailureReturnsTheOriginalView() {
        String b = bodyText(WRAP);
        assertTrue(b.contains("} catch (Throwable t) {"));
        assertTrue(b.contains("return content;"));
        assertFalse("must not swallow into null", b.contains("catch (Throwable t) {\n            return null;"));
    }

    @Test
    public void mainActivityOnlyDelegates() {
        List<String> lines = readLines(find(MAIN_REL));
        List<String> b = bodyAt(lines, signatureAt(lines, ACTIVITY_METHOD));
        assertEquals(Arrays.asList(
                        "return com.linyuan.app.ui.CollapseContentWrapper.wrap(this, content);"),
                statements(b));
        // L-011：折叠区初始化外提到 UiChromePanel，宿主适配器仍在 MainActivity。
        String src = read(MAIN_REL);
        assertTrue(src.contains("@Override public View wrapCollapseContent(View content) { return MainActivity.this.wrapCollapseContent(content); }"));
    }

    @Test
    public void fileStaysLf() {
        assertTrue("CollapseContentWrapper.java must stay LF", !read(REL).contains("\r\n"));
    }
}