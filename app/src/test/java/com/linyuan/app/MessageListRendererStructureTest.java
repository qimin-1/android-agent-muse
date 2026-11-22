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
 * 第 344 轮：主对话消息渲染集群（约 460 行）从 MainActivity 外提到 {@code ui/MessageListRenderer}。
 *
 * <p>本测试锁住三件事：① 新类持有全部渲染状态，并把 Activity 的容器/取数/绘制原语收敛成一个
 * {@code Host}；② Activity 只剩懒加载、Host 适配与两个一行转发；③ 搬家时唯一允许的改写是
 * 「回填两行 → host.repairConversationBackfill()」，其余行为针脚（DSH 卡片短路、吸收消息跳过、
 * 最后一条用户消息可编辑、记忆缓存回落）必须原样留在新类里。
 */
public class MessageListRendererStructureTest {

    private static final String ACT = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String RENDER = "src/main/java/com/linyuan/app/ui/MessageListRenderer.java";

    private static final String[] MOVED_OUT = {
            "private void addMessageView(",
            "private MessageBubble createMessageBubble(",
            "private boolean addMessageSections(",
            "private void addMessageAttachments(",
            "private boolean addThinkingAndToolSections(",
            "private boolean addMessageMemorySections(",
            "private void addMessageBodyAndFooter(",
            "private void renderMessageItems(",
            "private void addExpandOlderButton(",
            "private void addEmptyConversationHint(",
            "private List<AppDatabase.MessageItem> reloadRenderMessages()",
            "private void refreshRenderMemoryCache(",
            "private String cleanMessageToolLog(",
            "private int screenContentWidthPx()",
            "private void addImageGenSection(",
            "class MessageBubble {",
    };

    private static final String[] STATE_OWNED_BY_RENDERER = {
            "private long chatRenderOldestId = 0L;",
            "private int chatRenderLimit = CHAT_PAGE_SIZE;",
            "private long lastUserMsgIdForEdit = -1L;",
            "private java.util.Map<Long, AppDatabase.MemoryItem> renderMemoryCache;",
            "private boolean keepScrollOnNextRender = false;",
    };

    private static String act;
    private static String render;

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

    private static String render() {
        if (render == null) render = read(RENDER);
        return render;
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

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    @Test
    public void rendererOwnsAllRenderState() {
        String src = render();
        for (String field : STATE_OWNED_BY_RENDERER) {
            assertEquals("renderer must declare exactly one: " + field, 1, occurrences(src, field));
        }
        for (String bare : new String[]{
                "private long chatRenderOldestId",
                "private int chatRenderLimit",
                "private long lastUserMsgIdForEdit",
                "renderMemoryCache;",
                "keepScrollOnNextRender =",
        }) {
            assertFalse("state must not stay in Activity: " + bare, act().contains(bare));
        }
    }

    @Test
    public void hostInterfaceCoversEveryActivityPrimitive() {
        List<String> hostBody = body(lines(render()),
                "    public interface Host {");
        Set<String> names = new LinkedHashSet<String>();
        String hostText = String.join("\n", hostBody);
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;").matcher(hostText);
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 28, names.size());
        String adapter = String.join("\n", body(lines(act()),
                "    private MessageListRenderer.Host messageListHost() {"));
        for (String name : names) {
            assertTrue("Activity must implement Host." + name + "()",
                    adapter.contains(" " + name + "("));
        }
        assertTrue(adapter.contains("repairConversationBackfill"));
    }

    @Test
    public void activityKeepsOnlyLazyWiringAndOneLineForwards() {
        List<String> ls = lines(act());
        assertEquals("renderer field is the only handle",
                "    private MessageListRenderer renderer;", ls.get(bodyStart(ls,
                        "    private MessageListRenderer renderer;")));
        String factory = String.join("\n", body(ls,
                "    private MessageListRenderer renderer() {"));
        assertTrue(factory.contains("if (renderer == null) renderer = new MessageListRenderer(messageListHost());"));
        assertTrue(factory.contains("return renderer;"));
        assertTrue(String.join("\n", body(ls,
                "    private void renderAllMessages() {")).contains("renderer().renderAllMessages();"));
        assertTrue(String.join("\n", body(ls,
                "    private void appendMessageBubble(long id) {")).contains("renderer().appendMessageBubble(id);"));
        assertTrue(act().contains("renderer().setKeepScrollOnNextRender(true);"));
    }

    @Test
    public void movedMethodsNoLongerLiveInActivity() {
        for (String needle : MOVED_OUT) {
            assertFalse("must be gone from MainActivity: " + needle, act().contains(needle));
        }
    }

    @Test
    public void backfillRewriteIsRegisteredAndKeptInAdapter() {
        String adapter = String.join("\n", body(lines(act()),
                "    private MessageListRenderer.Host messageListHost() {"));
        int flag = adapter.indexOf(".remove(\"msg_conversation_backfill_v1\").apply();");
        int repair = adapter.indexOf("StartupRepairs.backfillConversationsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), currentConversationId);");
        assertTrue("flag must still be cleared", flag > 0);
        assertTrue("backfill must still run after the clear", repair > flag);
        assertEquals("the adapter must keep exactly one backfill call", 1, occurrences(adapter,
                "StartupRepairs.backfillConversationsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE)"));
        assertFalse("renderer must delegate the rewrite", render().contains("StartupRepairs"));
    }

    @Test
    public void rendererKeepsBehaviorPins() {
        String src = render();
        assertTrue("DSH 任务卡必须短路，不进气泡",
                src.contains("if (item.kind == AppDatabase.MSG_KIND_DSH_TASK) {"));
        assertTrue(src.contains("host.addDshTaskCard(container, item);"));
        assertTrue("吸收进回填的消息不再单独渲染",
                src.contains("if (backfill.absorbedIds.contains(item.id)) continue;"));
        assertTrue("最后一条用户消息可点击重编辑",
                src.contains("if (isUser && item.id == lastUserMsgIdForEdit) {"));
        assertTrue(src.contains("bubble.setOnClickListener(v -> host.showEditAndResendDialog(item));"));
        assertTrue("记忆缓存优先，未命中回落数据库",
                src.contains("return mi != null ? mi : host.db().getMemory(id);"));
        assertTrue("底栏仍接播放控制",
                src.contains("host.addPlayControls(actionRow, progressHost, footerItem, showChip)"));
        assertTrue("图片生成消息走专用区",
                src.contains("if (isImageGenMsg) {"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("MessageListRenderer.java must be LF", render().contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", act().contains("\r\n"));
    }
}