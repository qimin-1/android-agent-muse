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
 * 锁住第 197 轮对 buildLiveProcessViews 的拆分；第 345 轮整条实时气泡搬到
 * {@code ui/LiveProcessBubble} 后改读新文件：主方法仍只有 8 条编排。
 *
 * <p>这是通话/主对话「实时过程」气泡的骨架：窄屏要收缩包裹、宽屏要限宽，上下左右留白与状态行字号
 * 都不能差；重建前必须先清空上一轮的 8 个引用，否则新消息会写进旧视图。搬家只把 Activity 的
 * dp/col、宿主容器与滚动换成 host 调用。
 */
public class MainActivityLiveProcessViewsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/LiveProcessBubble.java";

    private static final String SIG = "    private void buildLiveProcessViews() {";

    private static final String SIG_RESET = "    private void resetLiveProcessRefs() {";

    private static final String SIG_WRAPPER = "    private LinearLayout buildLiveProcessWrapper() {";

    private static final String SIG_BUBBLE =
            "    private LinearLayout buildLiveProcessBubble(LinearLayout wrapper) {";

    private static final String SIG_STATUS =
            "    private void addLiveProcessStatusText(LinearLayout bubble) {";

    private static final String SIG_CONTAINER =
            "    private void attachLiveProcessContainer(LinearLayout bubble) {";

    private static final String[] MAIN = {
            "resetLiveProcessRefs();",
            "LinearLayout wrapper = buildLiveProcessWrapper();",
            "LinearLayout bubble = buildLiveProcessBubble(wrapper);",
            "addLiveProcessStatusText(bubble);",
            "attachLiveProcessContainer(bubble);",
            "host.messagesHost().addView(wrapper);",
            "liveProcessView = wrapper;",
            "host.scrollToBottom();",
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
        fail("LiveProcessBubble.java not found from " + new File("").getAbsolutePath());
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
    public void mainIsEightOrchestrationStatements() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildLiveProcessViews must stay small (was 64 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not clear refs", all.contains("liveReasoningBodyView = null;"));
        assertFalse("main must not create layouts", all.contains("new LinearLayout("));
        assertFalse("main must not build sections", all.contains("buildThreeLiveSections();"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_RESET, SIG_WRAPPER, SIG_BUBBLE, SIG_STATUS, SIG_CONTAINER}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void resetClearsAllEightReferences() {
        String b = bodyText(SIG_RESET);
        for (String field : new String[]{"liveReasoningBodyView", "liveContentBodyView", "liveToolBoxBody",
                "liveReasoningHeader", "liveToolHeader", "liveContentHeader",
                "liveReasoningWrapper", "liveToolWrapper"}) {
            assertTrue("must clear " + field, b.contains(field + " = null;"));
        }
    }

    @Test
    public void wrapperKeepsMargins() {
        String b = bodyText(SIG_WRAPPER);
        assertTrue(b.contains("wrapper.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("wrapper.setGravity(android.view.Gravity.START);"));
        assertTrue(b.contains("wp.setMargins(0, host.dp(4), host.dp(10), host.dp(4));"));
        assertTrue(b.contains("wrapper.setLayoutParams(wp);"));
        assertTrue(b.contains("return wrapper;"));
    }

    @Test
    public void bubbleKeepsBothWidthBranches() {
        String b = bodyText(SIG_BUBBLE);
        assertTrue(b.contains("bubble.setBackgroundResource(R.drawable.bubble_ai);"));
        assertTrue(b.contains("bubble.setElevation(host.dp(1));"));
        assertTrue(b.contains("if (host.useShrinkWrapBubble()) {"));
        assertTrue(b.contains("MaxWidthLinearLayout mw = new MaxWidthLinearLayout(host.activity());"));
        assertTrue(b.contains("mw.setMaxWidthPx(host.bubbleMaxWidthPx());"));
        assertTrue(b.contains("mw.setPadding(host.dp(15), host.dp(11), host.dp(15), host.dp(11));"));
        assertTrue(b.contains("wrapper.addView(mw);"));
        assertTrue(b.contains("bubble = mw;"));
        assertTrue(b.contains("int maxBubbleWidth = host.bubbleMaxWidthPx();"));
        assertTrue(b.contains("bubble.setPadding(host.dp(15), host.dp(11), host.dp(15), host.dp(11));"));
        assertTrue(b.contains("wrapper.addView(bubble);"));
        assertTrue(b.contains("return bubble;"));
    }

    @Test
    public void statusTextKeepsDefaultAndStyle() {
        String b = bodyText(SIG_STATUS);
        assertTrue(b.contains("liveProcessStatusText = new TextView(host.activity());"));
        assertTrue(b.contains("liveStatusText == null ? LiveProcessBubbleText.preparing() : liveStatusText"));
        assertTrue(b.contains("liveProcessStatusText.setTextColor(host.col(R.color.muted));"));
        assertTrue(b.contains("liveProcessStatusText.setTextSize(12);"));
        assertTrue(b.contains("bubble.addView(liveProcessStatusText);"));
    }

    @Test
    public void containerBuildsSectionsBeforeAttaching() {
        String b = bodyText(SIG_CONTAINER);
        assertTrue(b.contains("liveProcessContainer = new LinearLayout(host.activity());"));
        assertTrue(b.contains("liveProcessContainer.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("cp.setMargins(0, host.dp(8), 0, 0);"));
        assertTrue(b.indexOf("buildThreeLiveSections();") > 0);
        assertTrue(b.indexOf("buildThreeLiveSections();") < b.indexOf("bubble.addView(liveProcessContainer);"));
    }

    @Test
    public void fileStaysLf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("LiveProcessBubble.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("LiveProcessBubble.java not found");
    }
}