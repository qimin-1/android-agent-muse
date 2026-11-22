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
 * 锁住第 213 轮对 MainActivity.buildFilledSlot 的拆分：原来 62 行里连做「底板 → 缩略图/📄 内容 →
 * 文件名 → 右上角 ✕」，现在主方法只拿附件、拼三块并返回。
 *
 * <p>附件格是输入框上方的 42dp 小格：图片解不出要回落系统占位图、文件名 9sp 中间省略、✕ 是 16dp
 * 半透明圆形且点击移除指定下标。任何一处漏掉，用户会看到空白格或点了 ✕ 删错附件。
 */
public class MainActivityFilledSlotStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/AttachmentSlots.java";

    private static final String SIG = "    private View buildFilledSlot(final int index) {";

    private static final String SIG_BOX = "    private FrameLayout buildSlotBox() {";

    private static final String SIG_CONTENT = "    private LinearLayout buildSlotContent(Attach a) {";

    private static final String SIG_BADGE = "    private TextView buildSlotRemoveBadge(final int index) {";

    private static final String[] MAIN = {
            "Attach a = pending.get(index);",
            "FrameLayout box = buildSlotBox();",
            "LinearLayout content = buildSlotContent(a);",
            "FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);",
            "box.addView(content, clp);",
            "box.addView(buildSlotRemoveBadge(index));",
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
        fail("AttachmentSlots.java not found from " + new File("").getAbsolutePath());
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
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
    public void mainOnlyCollectsAndAssembles() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildFilledSlot must stay small (was 62 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesOrDecodes() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build backgrounds", all.contains("GradientDrawable"));
        assertFalse("main must not decode thumbs", all.contains("decodeThumb("));
        assertFalse("main must not wire remove", all.contains("removeAttachment(") || all.contains("remove(index)"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_CONTENT, SIG_BADGE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void boxKeepsSurfaceCornersAndBorder() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("bg.setColor(host.col(R.color.bg));"));
        assertTrue(b.contains("bg.setCornerRadius(host.dp(10));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("box.setBackground(bg);"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void contentKeepsImageAndDocBranches() {
        String b = bodyText(SIG_CONTENT);
        assertTrue(b.contains("content.setGravity(android.view.Gravity.CENTER);"));
        assertTrue(b.contains("content.setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4));"));
        assertTrue(b.contains("if (\"img\".equals(a.kind)) {"));
        assertTrue(b.contains("Bitmap bm = decodeThumb(a.path, host.dp(40));"));
        assertTrue(b.contains("iv.setImageResource(android.R.drawable.ic_menu_gallery);"));
        assertTrue(b.contains("iv.setScaleType(ImageView.ScaleType.CENTER_CROP);"));
        assertTrue(b.contains("new LinearLayout.LayoutParams(host.dp(42), host.dp(42))"));
        assertTrue(b.contains("ic.setText(\"📄\");"));
        assertTrue(b.contains("nm.setText(a.name == null ? \"\" : a.name);"));
        assertTrue(b.contains("nm.setTextSize(9);"));
        assertTrue(b.contains("android.text.TextUtils.TruncateAt.MIDDLE"));
        assertTrue(b.contains("return content;"));
    }

    @Test
    public void badgeKeepsOvalPositionAndClick() {
        String b = bodyText(SIG_BADGE);
        assertTrue(b.contains("x.setText(\"✕\");"));
        assertTrue(b.contains("x.setTextColor(0xFFFFFFFF);"));
        assertTrue(b.contains("xbg.setColor(0xCC3A4152);"));
        assertTrue(b.contains("xbg.setShape(GradientDrawable.OVAL);"));
        assertTrue(b.contains("host.dp(16), host.dp(16));"));
        assertTrue(b.contains("xlp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;"));
        assertTrue(b.contains("xlp.topMargin = host.dp(2);"));
        assertTrue(b.contains("xlp.rightMargin = host.dp(2);"));
        assertTrue(b.contains("x.setOnClickListener(v -> remove(index));"));
        assertTrue(b.contains("return x;"));
    }

    @Test
    public void fileStaysLf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("AttachmentSlots.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("AttachmentSlots.java not found");
    }
}