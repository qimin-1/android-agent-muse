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
 * 锁住第 279 轮对 GalleryView.showFullScreen 的拆分：原来 57 行里「弹窗骨架 → 图片底板与缩放图 → 参数抽屉
 * → 四个按钮 → 弹窗高度 → 四个监听」连读，现在图片区、参数抽屉、按钮监听各成一个方法。
 *
 * <p>全屏看图是相册里唯一带删除的动作：删除必须先 `dlg.dismiss()` 再走确认，否则确认框会被全屏弹窗压在
 * 下面；图片解码上限 1600、参数抽屉默认收起且最高 190dp、弹窗高度 0.9/0.82 都不能变。
 */
public class GalleryViewFullScreenStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/GalleryView.java";

    private static final String SIG = "    private void showFullScreen(final File img) {";

    private static final String SIG_IMG = "    private LinearLayout buildImageBox(File img) {";

    private static final String SIG_PARAMS = "    private NestedLimitScrollView buildParamScroll(File img) {";

    private static final String SIG_WIRE = "    private void wireFullScreenActions(final android.app.Dialog dlg, final File img,";

    private static final String[] MAIN = {
            "LinearLayout root = StyledDialog.card(act);",
            "root.addView(StyledDialog.title(act, GalleryText.fullScreenTitle(timeLabel(img))));",
            "LinearLayout imgBox = buildImageBox(img);",
            "root.addView(imgBox);",
            "final NestedLimitScrollView paramScroll = buildParamScroll(img);",
            "root.addView(paramScroll);",
            "Button save = StyledDialog.primaryBtn(act, GalleryText.saveButton());",
            "Button params = StyledDialog.ghostBtn(act, GalleryText.paramsButton());",
            "Button del = StyledDialog.dangerBtn(act, GalleryText.deleteButton());",
            "Button close = StyledDialog.ghostBtn(act, CommonLabels.close());",
            "root.addView(StyledDialog.buttonRows(act, save, params, del, close));",
            "final android.app.Dialog dlg = StyledDialog.showFixedHeight(act, root, 0.9f, 0.82f);",
            "wireFullScreenActions(dlg, img, paramScroll, save, params, del, close);",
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
        fail("GalleryView.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesAndShowsTheDialog() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showFullScreen must stay small (was 57 lines): " + b.size(), b.size() <= 24);
        assertEquals("full screen statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsOrWiresTheParts() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not decode the image", all.contains("decodeSampled("));
        assertFalse("main must not build the params box", all.contains("fillParamCards("));
        assertFalse("main must not toggle the params label", all.contains("收起参数"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_IMG, SIG_PARAMS, SIG_WIRE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void imageBoxKeepsDecodeCapAndFillWeight() {
        String b = bodyText(SIG_IMG);
        assertTrue(b.contains("new ZoomableImageView(act);"));
        assertTrue(b.contains("Bitmap bm = decodeSampled(img, 1600);"));
        assertTrue(b.contains("imgBoxBg.setCornerRadius(dp(12));"));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);"));
        assertTrue(b.contains("imgBoxLp.topMargin = dp(10);"));
        assertTrue(b.contains("return imgBox;"));
    }

    @Test
    public void paramScrollKeepsCapAndHiddenDefault() {
        String b = bodyText(SIG_PARAMS);
        assertTrue(b.contains("fillParamCards(paramBox, img);"));
        assertTrue(b.contains("paramScroll.setMaxHeightPx(dp(190));"));
        assertTrue(b.contains("paramScroll.setVisibility(View.GONE);"));
        assertTrue(b.contains("psLp.topMargin = dp(10);"));
        assertTrue(b.contains("return paramScroll;"));
    }

    @Test
    public void wireKeepsDeleteOrderAndLabels() {
        String b = bodyText(SIG_WIRE);
        assertTrue(b.contains("save.setOnClickListener(v -> saveToGallery(img));"));
        assertTrue(b.contains("paramScroll.setVisibility(show ? View.VISIBLE : View.GONE);"));
        assertTrue(b.contains("params.setText(show ? GalleryText.paramsExpanded() : GalleryText.paramsButton());"));
        assertTrue(b.contains("dlg.dismiss();"));
        assertTrue(b.contains("confirmDelete(img);"));
        assertTrue(b.contains("close.setOnClickListener(v -> dlg.dismiss());"));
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
        fail("GalleryView.java not found");
    }
}