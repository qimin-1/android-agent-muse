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
 * 锁住第 294 轮对 GmRoomPagePanel.renderChat 的拆分：原来 66 行里同时做「算是否贴近底部、逐条挂消息、按导出
 * 状态挂导出卡」，现在 renderChat 只按固定顺序调三个 helper，自己保留线程切换、可见性守卫与重绘骨架。
 *
 * <p>重绘顺序是行为契约：先记住视口是否贴底 → setRebuildingChat(true) → 清空 → 摘下直播成员卡 → 取消息与总数 →
 * 挂「加载更早」→ 逐条挂 → 重试卡 → setRebuildingChat(false) → 失败卡 → 问答卡 → 导出卡 → 条件滚到底。
 * 顺序一变，滚动位置与卡片层级都会跟着变。
 */
public class GmRoomPagePanelRenderChatStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmRoomPagePanel.java";

    private static final String SIG = "      void renderChat() {";

    private static final String SIG_NEAR = "      private boolean computeNearBottom() {";

    private static final String SIG_ROWS = "      private void appendMessageRows(List<AppDatabase.GmMessage> shownMsgs) {";

    private static final String SIG_EXPORT = "      private void appendExportCardIfNeeded(long viewRoom) {";

    private static final String[] MAIN = {
            "if (Looper.myLooper() != Looper.getMainLooper()) {",
            "this.h.ui().post(this::renderChat);",
            "} else if (this.h.chatList() != null) {",
            "long viewRoom = this.h.viewRoomId();",
            "if (viewRoom <= 0 || !this.h.isVisible()) return;",
            "boolean wasNearBottom = computeNearBottom();",
            "this.h.setRebuildingChat(true);",
            "this.h.chatList().removeAllViews();",
            "this.h.detachLiveMemberCard();",
            "List<AppDatabase.GmMessage> shownMsgs = this.db.listGmMessages(viewRoom, this.h.renderMsgLimit());",
            "int totalMsgs = this.db.countGmMessages(viewRoom);",
            "if (totalMsgs > shownMsgs.size()) {",
            "this.appendLoadMore(totalMsgs - shownMsgs.size());",
            "}",
            "appendMessageRows(shownMsgs);",
            "this.h.appendVisionRetryCard(viewRoom);",
            "this.h.setRebuildingChat(false);",
            "this.h.appendFailureCard(viewRoom);",
            "this.h.appendInquiryCard(viewRoom);",
            "appendExportCardIfNeeded(viewRoom);",
            "if (wasNearBottom && !this.h.userReadingHistory() && !this.h.chatUserTouching()) {",
            "this.h.scrollChatToBottom();",
            "}",
            "}",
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
        fail("GmRoomPagePanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainKeepsTheRebuildSkeleton() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("renderChat must stay under the 55-line bar (was 66): " + b.size(), b.size() <= 42);
        assertEquals("renderChat statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainDelegatesRowsAndExportCard() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create message rows", all.contains("new TextView("));
        assertFalse("main must not build cards", all.contains("buildMessageCard("));
        assertFalse("main must not read export state", all.contains("getGmRoom("));
        assertFalse("main must not append export card directly", all.contains("appendExportCard("));
    }

    @Test
    public void renderOrderIsPreserved() {
        String all = String.join("\n", statements(bodyAt(sourceLines(), signatureAt(sourceLines(), SIG))));
        String[] order = {
                "computeNearBottom()",
                "setRebuildingChat(true)",
                "removeAllViews()",
                "detachLiveMemberCard()",
                "listGmMessages(",
                "appendLoadMore(",
                "appendMessageRows(",
                "appendVisionRetryCard(",
                "setRebuildingChat(false)",
                "appendFailureCard(",
                "appendInquiryCard(",
                "appendExportCardIfNeeded(",
                "scrollChatToBottom()",
        };
        int prev = -1;
        for (String step : order) {
            int at = all.indexOf(step);
            assertTrue("step missing: " + step, at >= 0);
            assertTrue("step out of order: " + step, at > prev);
            prev = at;
        }
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_NEAR, SIG_ROWS, SIG_EXPORT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void nearBottomKeeps160DpAndSwallowsErrors() {
        String b = bodyText(SIG_NEAR);
        assertTrue(b.contains("boolean wasNearBottom = true;"));
        assertTrue(b.contains("View child = this.h.chatScroll() == null ? null : this.h.chatScroll().getChildAt(0);"));
        assertTrue(b.contains("< this.dp(160);"));
        assertTrue(b.contains("} catch (Exception var6) {"));
        assertTrue(b.contains("return wasNearBottom;"));
    }

    @Test
    public void messageRowsKeepSystemStyle() {
        String b = bodyText(SIG_ROWS);
        assertTrue(b.contains("for(AppDatabase.GmMessage m : shownMsgs) {"));
        assertTrue(b.contains("if (\"system\".equals(m.kind)) {"));
        assertTrue(b.contains("sys.setTextSize(11.0F);"));
        assertTrue(b.contains("sys.setGravity(17);"));
        assertTrue(b.contains("sys.setPadding(0, this.dp(8), 0, this.dp(8));"));
        assertTrue(b.contains("this.h.chatList().addView(this.h.buildMessageCard(m));"));
    }

    @Test
    public void exportCardKeepsStatesAndStaleRule() {
        String b = bodyText(SIG_EXPORT);
        assertTrue(b.contains("String exportState = cardRoom == null || cardRoom.exportState == null ? \"idle\" : cardRoom.exportState;"));
        assertTrue(b.contains("final boolean runningStale = \"running\".equals(exportState)"));
        assertTrue(b.contains("&& !(this.h.exportRunning() && this.h.exportLiveRoomId() == viewRoom);"));
        assertTrue(b.contains("AppDatabase.GmDoc latest = docs.isEmpty() ? null : (AppDatabase.GmDoc) docs.get(0);"));
        assertTrue(b.contains("if (\"running\".equals(exportState) || \"failed\".equals(exportState) || latest != null) {"));
        assertTrue(b.contains("this.appendExportCard(viewRoom, cardRoom, exportState, runningStale, latest);"));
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
        fail("GmRoomPagePanel.java not found");
    }
}