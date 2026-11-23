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
 * 锁住第 275 轮对 MessageMediaViews.addImageAttachment 的拆分：原来 59 行里「解码 → 缩略图全套样式 →
 * 插行 → 两个监听 → 折叠按钮全套样式 → 插按钮 → 折叠监听」连读，现在缩略图与折叠按钮各成一个方法。
 *
 * <p>图片附件默认折叠（用户 2026-10 要求「别一进来就一张大图」）：缩略图必须是 GONE、最大 200dp、
 * 黑底 8dp 圆角、2dp 内距；按钮文案在「📷 查看图片 / 📷 收起图片」之间切换；点图全屏、长按跳到该消息。
 * 解码失败必须返回 false 让调用方不占位。
 */
public class MessageMediaViewsImageStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MessageMediaViews.java";

    private static final String SIG = "    public static boolean addImageAttachment(Host host, LinearLayout wrapper,";

    private static final String SIG_THUMB = "    private static ImageView buildImageThumb(Activity act, int dp, Bitmap fullBmp) {";

    private static final String SIG_TOGGLE = "    private static Button buildImageToggle(Host host, int dp) {";

    private static final String[] MAIN = {
            "final Activity act = host.activity();",
            "final int dp = host.dp(1);",
            "final Bitmap fullBmp = host.decodeScaled(imagePath, 600);",
            "if (fullBmp == null) return false;",
            "final ImageView imgView = buildImageThumb(act, dp, fullBmp);",
            "LinearLayout imgRow = new LinearLayout(act);",
            "imgRow.setOrientation(LinearLayout.HORIZONTAL);",
            "imgRow.setGravity(isUser ? Gravity.END : Gravity.START);",
            "imgRow.addView(imgView);",
            "wrapper.addView(imgRow, 0);",
            "imgView.setOnClickListener(v -> host.showFullscreenImages(msgId, imagePath));",
            "imgView.setOnLongClickListener(v -> {",
            "host.scrollToMessage(msgId);",
            "return true;",
            "});",
            "final Button imgToggle = buildImageToggle(host, dp);",
            "wrapper.addView(imgToggle, 1);",
            "imgToggle.setOnClickListener(v -> {",
            "boolean show = imgView.getVisibility() != View.VISIBLE;",
            "imgView.setVisibility(show ? View.VISIBLE : View.GONE);",
            "imgToggle.setText(show ? MessageMediaText.imageCollapse() : MessageMediaText.imageView());",
            "});",
            "return true;",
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
        fail("MessageMediaViews.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyWiresImageAndToggle() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addImageAttachment must stay small (was 59 lines): " + b.size(), b.size() <= 30);
        assertEquals("image attachment statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsDecodeGuard() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertTrue(all.contains("if (fullBmp == null) return false;"));
        assertTrue(all.contains("host.decodeScaled(imagePath, 600)"));
        assertFalse("main must not style the thumb", all.contains("setCornerRadius("));
        assertFalse("main must not style the button", all.contains("setBackgroundResource("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_THUMB, SIG_TOGGLE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void thumbStaysHiddenAndCapped() {
        String b = bodyText(SIG_THUMB);
        assertTrue(b.contains("imgView.setAdjustViewBounds(true);"));
        assertTrue(b.contains("imgView.setScaleType(ImageView.ScaleType.FIT_CENTER);"));
        assertTrue(b.contains("imgBg.setCornerRadius(dp * 8);"));
        assertTrue(b.contains("imgBg.setColor(0xFF000000);"));
        assertTrue(b.contains("imgView.setPadding(dp * 2, dp * 2, dp * 2, dp * 2);"));
        assertTrue(b.contains("final int displaySize = dp * 200;"));
        assertTrue(b.contains("imgView.setMaxWidth(displaySize);"));
        assertTrue(b.contains("imgView.setMaxHeight(displaySize);"));
        assertTrue(b.contains("imgView.setVisibility(View.GONE);"));
        assertTrue(b.contains("return imgView;"));
    }

    @Test
    public void toggleKeepsGhostStyleAndLabels() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("imgToggle.setText(MessageMediaText.imageView());"));
        assertTrue(b.contains("imgToggle.setBackgroundResource(R.drawable.btn_ghost);"));
        assertTrue(b.contains("imgToggle.setPadding(dp * 10, dp * 4, dp * 10, dp * 4);"));
        assertTrue(b.contains("toggleParams.setMargins(0, 0, 0, dp * 6);"));
        assertTrue(b.contains("return imgToggle;"));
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
        fail("MessageMediaViews.java not found");
    }
}