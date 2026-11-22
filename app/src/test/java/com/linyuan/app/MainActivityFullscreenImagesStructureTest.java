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
 * 锁住第 186 轮对 MainActivity.showFullscreenImages 的拆分：原来 74 行里连做「扫图片消息 →
 * 搭黑色遮罩/横向滚动 → 逐张解码挂页 → 挂到根视图并滚到起始页」四件事，现在主方法只剩 7 条语句，
 * 细节分给 collectFullscreenGallery / buildFullscreenOverlay / addFullscreenPages / attachFullscreenOverlay。
 *
 * <p>全屏看图是图片消息唯一的查看入口：起点定位错一张、长按不回跳、遮罩不占满屏，用户就会
 * 觉得「点了没反应」。这里把四段的结构与关键行为逐条钉住。
 */
public class MainActivityFullscreenImagesStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG =
            "    private void showFullscreenImages(long currentMsgId, String currentPath) {";

    private static final String[] MAIN = {
            "final FullscreenGallery gallery = collectFullscreenGallery(currentMsgId, currentPath);",
            "if (gallery == null) return;",
            "final int screenW = getResources().getDisplayMetrics().widthPixels;",
            "final int screenH = getResources().getDisplayMetrics().heightPixels;",
            "OverlayShell shell = buildFullscreenOverlay();",
            "addFullscreenPages(shell.row, gallery, screenW, screenH);",
            "attachFullscreenOverlay(shell, gallery.startIndex, screenW);",
    };

    private static final String[] HELPERS = {
            "collectFullscreenGallery", "buildFullscreenOverlay", "addFullscreenPages",
            "attachFullscreenOverlay",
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
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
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
    public void mainIsAShortSkeleton() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showFullscreenImages must stay small (was 74 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsOrDecodesViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create the overlay", all.contains("new android.widget.FrameLayout("));
        assertFalse("main must not decode bitmaps", all.contains("decodeScaled("));
        assertFalse("main must not attach to the root view", all.contains("addView(shell.overlay)"));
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
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void holdersExistForGalleryAndOverlay() {
        String all = String.join("\n", sourceLines());
        assertTrue("FullscreenGallery holder missing",
                all.contains("private static final class FullscreenGallery"));
        assertTrue("OverlayShell holder missing",
                all.contains("private static final class OverlayShell"));
    }

    @Test
    public void collectKeepsExistingFileFilterAndStartIndex() {
        String b = bodyText("collectFullscreenGallery");
        assertTrue(b.contains("db.listMessagesInConversation(currentConversationId)"));
        assertTrue(b.contains("if (p != null && new File(p).exists())"));
        assertTrue(b.contains("if (imgPaths.isEmpty()) return null;"));
        assertTrue(b.contains("imgMsgIds.get(i) == currentMsgId && imgPaths.get(i).equals(currentPath)"));
        assertTrue(b.contains("return new FullscreenGallery(imgMsgIds, imgPaths, startIdx);"));
    }

    @Test
    public void overlayStaysBlackAndFullScreen() {
        String b = bodyText("buildFullscreenOverlay");
        assertTrue(b.contains("overlay.setBackgroundColor(0xFF000000);"));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT"));
        assertTrue(b.contains("overlay.setClickable(true);"));
        assertTrue(b.contains("overlay.setFocusable(true);"));
        assertTrue(b.contains("hsv.setHorizontalScrollBarEnabled(false);"));
        assertTrue(b.contains("row.setGravity(Gravity.CENTER);"));
        assertTrue(b.contains("return new OverlayShell(overlay, hsv, row);"));
    }

    @Test
    public void pagesKeepClickAndLongPress() {
        String b = bodyText("addFullscreenPages");
        assertTrue(b.contains("final int decodeSide = Math.max(screenW, screenH);"));
        assertTrue(b.contains("if (bmp == null) continue;"));
        assertTrue(b.contains("iv.setOnClickListener(v -> closeFullscreenImages());"));
        assertTrue(b.contains("scrollToMessage(msgId);"));
        assertTrue(b.contains("return true;"));
    }

    @Test
    public void attachKeepsOverlayHandleAndStartScroll() {
        String b = bodyText("attachFullscreenOverlay");
        assertTrue(b.contains("ViewGroup rootContent = (ViewGroup) findViewById(android.R.id.content);"));
        assertTrue(b.contains("rootContent.addView(shell.overlay);"));
        assertTrue(b.contains("fullscreenImageOverlay = shell.overlay;"));
        assertTrue(b.contains("final int startScroll = startIndex * screenW;"));
        assertTrue(b.contains("shell.hsv.post(() -> shell.hsv.scrollTo(startScroll, 0));"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}