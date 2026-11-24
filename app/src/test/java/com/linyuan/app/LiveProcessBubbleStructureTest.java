package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 第 345 轮：主对话「实时过程气泡」从 MainActivity 外提到 {@code ui/LiveProcessBubble}。
 *
 * <p>搬走的是整条流式展示链：状态行 + 思考/工具/回答三段折叠区、两个缓冲区与 80ms 合并刷新、
 * 气泡被摘掉后的自动重建、「首次出现才响提示音」、以及收尾时的 flushNow。Activity 只留懒加载、
 * Host 适配与同名一行转发；唯一两处登记改写是 finishReplyUi 的「清标记 + flush」和
 * primeBrowserIsland 的「读正文缓冲」。
 */
public class LiveProcessBubbleStructureTest {

    private static final String ACT = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String BUBBLE = "src/main/java/com/linyuan/app/ui/LiveProcessBubble.java";

    private static final String[] MOVED_OUT = {
            "private void buildLiveProcessViews(",
            "private void resetLiveProcessRefs(",
            "private LinearLayout buildLiveProcessWrapper(",
            "private LinearLayout buildLiveProcessBubble(",
            "private void addLiveProcessStatusText(",
            "private void attachLiveProcessContainer(",
            "private boolean isLiveProcessAttached(",
            "private void buildThreeLiveSections(",
            "private void requestLiveFlush(",
            "private void flushLiveBuffers(",
            "private void liveProcessHost(",
    };

    private static final String[] STATE_OWNED_BY_BUBBLE = {
            "private final StringBuilder liveReasoningBuf = new StringBuilder();",
            "private final StringBuilder liveContentBuf = new StringBuilder();",
            "private final Object liveBufLock = new Object();",
            "private boolean liveFlushPosted = false;",
            "private String liveStatusText = LiveProcessBubbleText.preparing();",
            "private static final long LIVE_FLUSH_MS = 80L;",
    };

    private static String act;
    private static String bubble;

    private static synchronized String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String act() {
        if (act == null) act = read(ACT);
        return act;
    }

    private static String bubble() {
        if (bubble == null) bubble = read(BUBBLE);
        return bubble;
    }

    private static List<String> lines(String text) {
        List<String> out = new ArrayList<String>();
        for (String line : text.split("\n", -1)) {
            out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
        }
        return out;
    }

    private static int bodyStart(List<String> ls, String sig) {
        int hit = -1;
        for (int i = 0; i < ls.size(); i++) {
            if (ls.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> body(List<String> ls, String sig) {
        int decl = bodyStart(ls, sig);
        int open = decl;
        while (!ls.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < ls.size(); j++) {
            depth += count(ls.get(j), '{') - count(ls.get(j), '}');
            if (depth == 0) return ls.subList(open + 1, j);
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int occurrences(String text, String needle) {
        int n = 0, at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }

    @Test
    public void bubbleOwnsAllStreamingState() {
        String src = bubble();
        for (String field : STATE_OWNED_BY_BUBBLE) {
            assertEquals("bubble must declare exactly one: " + field, 1, occurrences(src, field));
        }
        for (String bare : new String[]{
                "liveReasoningBuf",
                "liveContentBuf",
                "liveBufLock",
                "liveFlushPosted",
                "liveStatusText",
                "LIVE_FLUSH_MS",
        }) {
            assertFalse("state must not stay in Activity: " + bare, act().contains(bare));
        }
    }

    @Test
    public void hostInterfaceCoversEveryActivityPrimitive() {
        List<String> hostBody = body(lines(bubble()), "    public interface Host {");
        Set<String> names = new LinkedHashSet<String>();
        String hostText = String.join("\n", hostBody);
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;").matcher(hostText);
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 22, names.size());
        String adapter = String.join("\n", body(lines(act()),
                "    private LiveProcessBubble.Host liveProcessHost() {"));
        for (String name : names) {
            assertTrue("Activity must implement Host." + name + "()", adapter.contains(" " + name + "("));
        }
    }

    @Test
    public void activityKeepsOnlyLazyWiringAndOneLineForwards() {
        List<String> ls = lines(act());
        assertEquals("    private LiveProcessBubble liveBubble;", ls.get(bodyStart(ls,
                "    private LiveProcessBubble liveBubble;")));
        String factory = String.join("\n", body(ls, "    private LiveProcessBubble liveBubble() {"));
        assertTrue(factory.contains("if (liveBubble == null) liveBubble = new LiveProcessBubble(liveProcessHost());"));
        assertTrue(factory.contains("return liveBubble;"));
        assertTrue(String.join("\n", body(ls, "    void showLiveProcess() {")).contains("liveBubble().showLiveProcess();"));
        assertTrue(String.join("\n", body(ls, "    private void setLiveStatus(String status) {")).contains("liveBubble().setLiveStatus(status);"));
        assertTrue(String.join("\n", body(ls, "    void appendLiveReasoning(String delta) {")).contains("liveBubble().appendLiveReasoning(delta);"));
        assertTrue(String.join("\n", body(ls, "    void appendLiveContent(String delta) {")).contains("liveBubble().appendLiveContent(delta);"));
        assertTrue(String.join("\n", body(ls, "    void appendLiveTool(String name, String argSummary, boolean start) {")).contains("liveBubble().appendLiveTool(name, argSummary, start);"));
        assertTrue(String.join("\n", body(ls, "    void discardLiveRound(String reason) {")).contains("liveBubble().discardLiveRound(reason);"));
        assertTrue(String.join("\n", body(ls, "    void removeLiveProcess() {")).contains("liveBubble().removeLiveProcess();"));
    }

    @Test
    public void movedInternalsNoLongerLiveInActivity() {
        for (String needle : MOVED_OUT) {
            assertFalse("must be gone from MainActivity: " + needle, act().contains(needle));
        }
    }

    @Test
    public void finishAndIslandRewritesAreRegistered() {
        assertTrue("finishReplyUi must flush through the bubble",
                act().contains("liveBubble().flushNow();"));
        assertTrue("primeBrowserIsland must read the bubble buffer",
                read("src/main/java/com/linyuan/app/ui/IslandBridge.java").contains("String c = host.liveContent();"));
        assertFalse("flushLiveBuffers must not be called from Activity", act().contains("flushLiveBuffers("));
        assertTrue("flushNow keeps the original reset-then-flush order",
                bubble().indexOf("liveFlushPosted = false;\n        flushLiveBuffers();") > 0);
        assertTrue("contentText reads under the lock",
                bubble().contains("synchronized (liveBufLock) {\n            return liveContentBuf.toString();"));
    }

    @Test
    public void streamingBehaviorPinsSurvive() {
        String src = bubble();
        assertTrue("首次展开才响思考音", src.contains("if (needOpen) WorkSound.play(host.activity(), WorkSound.EV_THINK, false);"));
        assertTrue("首次展开才响回答音", src.contains("if (needOpen) WorkSound.play(host.activity(), WorkSound.EV_REPLY, false);"));
        assertTrue("工具开始才响工具音", src.contains("WorkSound.play(host.activity(), WorkSound.EV_TOOL, false);"));
        assertTrue("被摘掉要重建并留日志", src.contains("\"VC_LIVE\",")
                && src.contains("LiveProcessBubbleText.detachedRebuild("));
        assertTrue("三段标题", src.contains("LiveProcessBubbleText.thinkingHeader()")
                && src.contains("LiveProcessBubbleText.toolHeader()")
                && src.contains("LiveProcessBubbleText.answerHeader()"));
        assertTrue("工具链接可点", src.contains("LinkMovementMethod.getInstance()"));
        assertTrue("收尾必须摘掉气泡", src.contains("((android.view.ViewGroup) liveProcessView.getParent()).removeView(liveProcessView);"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("LiveProcessBubble.java must be LF", bubble().contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", act().contains("\r\n"));
    }
}