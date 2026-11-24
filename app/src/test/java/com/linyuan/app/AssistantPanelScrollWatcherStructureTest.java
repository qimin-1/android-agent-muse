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
 * 锁住第 193 轮对 bindScrollWatcher 的拆分形状（r627 起整块外提到 {@code AsstScrollWatcher}）：
 * 触摸守卫 → 建「↓」按钮并挂点击 → 监听滚动显隐，主方法只按原顺序调三个 helper。
 *
 * <p>这段决定助手面板的「自动贴底」手感：手指按住时不抢滚动、松手 1.2 秒后才恢复，
 * 「↓」按钮 40dp、右下角、离底 80dp 才出现。任何一处阈值或顺序变动，用户都会立刻感觉到。
 */
public class AssistantPanelScrollWatcherStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AsstScrollWatcher.java";

    private static final String SIG = "    void bind() {";

    private static final String[] MAIN = {
            "attachTouchWatcher();",
            "createScrollDownButton();",
            "attachVisibilityWatcher();",
    };

    private static final String[] HELPERS = {
            "attachTouchWatcher", "createScrollDownButton", "attachVisibilityWatcher",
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
        fail("AsstScrollWatcher.java not found from " + new File("").getAbsolutePath());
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

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainIsThreeCallsInOriginalOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("bind must stay tiny (was 38 lines): " + b.size(), b.size() <= 8);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTheButtonOrListens() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not wire touch", all.contains("setOnTouchListener("));
        assertFalse("main must not build the button", all.contains("scrollDownBtn = new Button("));
        assertFalse("main must not listen to scrolling", all.contains("addOnScrollChangedListener("));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
                if (t.equals(name + "();")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void touchWatcherKeepsTheHoldAndReleaseDelay() {
        String b = bodyText("attachTouchWatcher");
        assertTrue(b.contains("scroll.setOnTouchListener((v, e) -> {"));
        assertTrue(b.contains("if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {"));
        assertTrue(b.contains("userTouching = true;"));
        assertTrue(b.contains("|| e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {"));
        assertTrue(b.contains("scroll.postDelayed(() -> { userTouching = false; }, 1200);"));
        assertTrue(b.contains("return false;"));
    }

    @Test
    public void downButtonKeepsLookPlacementAndClick() {
        String b = bodyText("createScrollDownButton");
        assertTrue(b.contains("scrollDownBtn = new Button(act());"));
        assertTrue(b.contains("scrollDownBtn.setText(\"↓\");"));
        assertTrue(b.contains("scrollDownBtn.setBackgroundResource(R.drawable.fab_accent);"));
        assertTrue(b.contains("scrollDownBtn.setVisibility(View.GONE);"));
        assertTrue(b.contains("userTouching = false;"));
        assertTrue(b.contains("scroll.fullScroll(View.FOCUS_DOWN);"));
        assertTrue(b.contains("scrollDownBtn.setVisibility(View.GONE);"));
        assertTrue(b.contains("act().dp(40), act().dp(40));"));
        assertTrue(b.contains("blp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;"));
        assertTrue(b.contains("blp.setMargins(0, 0, act().dp(10), act().dp(10));"));
        assertTrue(b.contains("downLayer.addView(scrollDownBtn, blp);"));
    }

    @Test
    public void visibilityWatcherKeepsTheEightyDpThreshold() {
        String b = bodyText("attachVisibilityWatcher");
        assertTrue(b.contains("scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {"));
        assertTrue(b.contains("if (scrollDownBtn == null) {"));
        assertTrue(b.contains("View child = scroll.getChildAt(0);"));
        assertTrue(b.contains("int diff = child.getBottom() - (scroll.getHeight() + scroll.getScrollY());"));
        assertTrue(b.contains("diff > act().dp(80) ? View.VISIBLE : View.GONE"));
    }

    @Test
    public void fileStaysOneConsistentLineEnding() {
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
        fail("AsstScrollWatcher.java not found");
    }
}