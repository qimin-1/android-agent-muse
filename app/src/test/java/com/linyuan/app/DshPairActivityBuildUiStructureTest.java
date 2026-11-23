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
 * 锁住第 258 轮对 DshPairActivity.buildUi 的拆分：原来 66 行里「根 FrameLayout + 取景 TextureView +
 * 压暗遮罩 + 顶栏（返回/标题/手动输入）+ 底栏（状态行/两行提示）+ setContentView」连读，
 * 现在顶栏与底栏各成一个方法，主方法只叠层。
 *
 * <p>配对页是用户扫码进 App 的第一屏：顶栏返回键、右侧「手动输入」是相机不可用时的唯一出路；
 * 底栏那句「电脑上打开 dsh 设置 →「手机配对」→…」与「二维码 5 分钟内有效」是用户操作指引，
 * 状态行文案还会被 setStatus 改写。任何一处顺序或文案走动都会让用户卡在这一屏。
 */
public class DshPairActivityBuildUiStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/DshPairActivity.java";

    private static final String SIG = "    private void buildUi() {";

    private static final String SIG_TOP = "    private LinearLayout buildTopBar() {";

    private static final String SIG_BOTTOM = "    private LinearLayout buildBottomBar() {";

    private static final String[] MAIN = {
            "root = new FrameLayout(this);",
            "root.setBackgroundColor(Color.BLACK);",
            "textureView = new TextureView(this);",
            "root.addView(textureView, new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));",
            "overlay = new ScanOverlay(this);",
            "root.addView(overlay, new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));",
            "root.addView(buildTopBar(), new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));",
            "root.addView(buildBottomBar(), new FrameLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,",
            "Gravity.BOTTOM));",
            "setContentView(root);",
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
        fail("DshPairActivity.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyStacksThreeLayers() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildUi must stay small (was 66 lines): " + b.size(), b.size() <= 24);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsBars() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create the top bar", all.contains("LinearLayout top"));
        assertFalse("main must not create the bottom bar", all.contains("LinearLayout bottom"));
        assertFalse("main must not wire manual input", all.contains("showManualInput"));
        assertFalse("main must not set status text", all.contains("statusView.setText"));
    }

    @Test
    public void helpersFollowTheMainMethodInLayerOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TOP, SIG_BOTTOM}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void topBarKeepsBackTitleAndManualEntry() {
        String b = bodyText(SIG_TOP);
        assertTrue(b.contains("top.setOrientation(LinearLayout.HORIZONTAL);"));
        assertTrue(b.contains("top.setPadding(dp(12), dp(34), dp(12), dp(8));"));
        assertTrue(b.contains("back.setText(\"←\");"));
        assertTrue(b.contains("back.setOnClickListener(v -> finish());"));
        assertTrue(b.contains("title.setText(DshPairUiText.titleScan());"));
        assertTrue(b.contains("title.setTypeface(null, android.graphics.Typeface.BOLD);"));
        assertTrue(b.contains("ViewGroup.LayoutParams.WRAP_CONTENT, 1f));"));
        assertTrue(b.contains("manual.setText(DshPairUiText.manualInput());"));
        assertTrue(b.contains("manual.setTextColor(Color.parseColor(\"#6AA4FF\"));"));
        assertTrue(b.contains("manual.setOnClickListener(v -> showManualInput());"));
        assertTrue(b.contains("return top;"));
    }

    @Test
    public void bottomBarKeepsStatusAndHint() {
        String b = bodyText(SIG_BOTTOM);
        assertTrue(b.contains("bottom.setPadding(dp(24), dp(12), dp(24), dp(40));"));
        assertTrue(b.contains("statusView = new TextView(this);"));
        assertTrue(b.contains("statusView.setText(DshPairUiText.statusAlignQr());"));
        assertTrue(b.contains("statusView.setTextSize(14);"));
        assertTrue(b.contains("bottom.addView(statusView);"));
        assertTrue(b.contains("hint.setText(DshPairUiText.hintScan());"));
        assertTrue(b.contains("hint.setTextColor(Color.parseColor(\"#B9C3D4\"));"));
        assertTrue(b.contains("hint.setTextSize(11.5f);"));
        assertTrue(b.contains("hint.setLineSpacing(dp(3), 1f);"));
        assertTrue(b.contains("hlp.topMargin = dp(8);"));
        assertTrue(b.contains("bottom.addView(hint, hlp);"));
        assertTrue(b.contains("return bottom;"));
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
        fail("DshPairActivity.java not found");
    }
}