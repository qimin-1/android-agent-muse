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
 * 锁住第 223 轮对 renderAllMessages 的拆分，第 344 轮随整条渲染链外提到
 * {@code ui/MessageListRenderer} 后改读新文件：主方法仍只按顺序调用五个 helper。
 *
 * <p>这是主对话的整屏重绘：回填只在「本会话为空但库里有无会话消息」时触发一次；记忆缓存失败必须
 * 回落 null；空对话要显示「新对话已开启」；`absorbedIds` 的消息不能再单独成气泡；渲染完必须清缓存
 * 并按 `keepScrollOnNextRender` 决定是否滚底。搬家只把 Activity 的取数/容器/绘制原语换成 host 调用。
 */
public class MainActivityRenderAllMessagesStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MessageListRenderer.java";

    private static final String SIG = "    public void renderAllMessages() {";

    private static final String SIG_RELOAD =
            "    private List<AppDatabase.MessageItem> reloadRenderMessages() {";

    private static final String SIG_CACHE =
            "    private void refreshRenderMemoryCache(List<AppDatabase.MessageItem> items) {";

    private static final String SIG_HINT = "    private void addEmptyConversationHint() {";

    private static final String SIG_ITEMS =
            "    private void renderMessageItems(List<AppDatabase.MessageItem> items) {";

    private static final String[] MAIN = {
            "List<AppDatabase.MessageItem> items = reloadRenderMessages();",
            "final int olderCount = chatRenderOldestId > 0",
            "? host.db().countMessagesInConversationBefore(host.conversationId(), chatRenderOldestId) : 0;",
            "host.callMessagesContainer().removeAllViews();",
            "host.messagesContainer().removeAllViews();",
            "if (olderCount > 0) {",
            "addExpandOlderButton(olderCount);",
            "}",
            "refreshRenderMemoryCache(items);",
            "lastUserMsgIdForEdit = host.db().lastUserMessageIdInConversation(host.conversationId());",
            "if (items.isEmpty()) addEmptyConversationHint();",
            "renderMessageItems(items);",
            "renderMemoryCache = null;",
            "if (!keepScrollOnNextRender) {",
            "host.scrollToBottom();",
            "}",
            "keepScrollOnNextRender = false;",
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
        fail("MessageListRenderer.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlySequencesFiveSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("renderAllMessages must stay small (was 55 lines): " + b.size(), b.size() <= 24);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerLoadsOrBuilds() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not query messages", all.contains("listMessagesInConversationBefore("));
        assertFalse("main must not build the hint", all.contains("new TextView("));
        assertFalse("main must not loop bubbles", all.contains("for (AppDatabase.MessageItem item"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_RELOAD, SIG_CACHE, SIG_HINT, SIG_ITEMS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void reloadKeepsBackfillTriggerAndOldestId() {
        String b = bodyText(SIG_RELOAD);
        assertTrue(b.contains("chatRenderOldestId = 0L;"));
        assertTrue(b.contains("host.db().listMessagesInConversationBefore(host.conversationId(), 0, chatRenderLimit);"));
        assertTrue(b.contains("if (items.isEmpty() && host.db().countMessagesWithoutConversation() > 0) {"));
        assertTrue("回填仍由 Activity 侧一次性执行（标记清除 + StartupRepairs）",
                b.contains("host.repairConversationBackfill();"));
        assertTrue(b.contains("items = host.db().listMessagesInConversationBefore(host.conversationId(), 0, chatRenderLimit);"));
        assertTrue(b.contains("if (!items.isEmpty()) chatRenderOldestId = items.get(0).id;"));
        assertTrue(b.contains("return items;"));
    }

    @Test
    public void cacheFallsBackToNullOnFailure() {
        String b = bodyText(SIG_CACHE);
        assertTrue(b.contains("com.linyuan.app.core.MessageRenderPlan.collectMemoryIds(items)"));
        assertTrue(b.contains("renderMemoryCache = memIds.isEmpty() ? null : host.db().getMemoriesByIds(memIds);"));
        assertTrue(b.contains("} catch (Exception e) {"));
        assertTrue(b.contains("renderMemoryCache = null;"));
    }

    @Test
    public void hintKeepsCopyAndPadding() {
        String b = bodyText(SIG_HINT);
        assertTrue(b.contains("emptyHint.setText(MessageListText.newChat());"));
        assertTrue(b.contains("emptyHint.setTextColor(host.col(R.color.faint));"));
        assertTrue(b.contains("emptyHint.setTextSize(14);"));
        assertTrue(b.contains("emptyHint.setGravity(android.view.Gravity.CENTER);"));
        assertTrue(b.contains("emptyHint.setPadding(0, host.dp(80), 0, 0);"));
        assertTrue(b.contains("host.callMessagesContainer().addView(emptyHint);"));
    }

    @Test
    public void itemsSkipAbsorbedIdsAndPassBubbleBody() {
        String b = bodyText(SIG_ITEMS);
        assertTrue(b.contains("com.linyuan.app.core.MessageRenderPlan.planBackfill(items);"));
        assertTrue(b.contains("if (backfill.absorbedIds.contains(item.id)) continue;"));
        assertTrue(b.contains("addMessageView(host.callMessagesContainer(), item, backfill.bodyOfBubble.get(item.id));"));
    }

    @Test
    public void fileStaysLf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("MessageListRenderer.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MessageListRenderer.java not found");
    }
}