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
 * 第 349 轮：群聊「管理员思考中」实时卡片从 GroupChatManager 外提到
 * {@code groupchat/GmLiveAdminCard}。
 *
 * <p>锁住：① 卡片的九个视图字段与工具缓冲归新类所有；② 管理器只保留 UI 线程边界、
 * 房间号门禁的调用点与「会长」节奏；③ 建卡四段（标题 / 思考 / 工具 / 正文）与尺寸不变；
 * ④ 工具行仍统计降级条数、剥前缀并逐行着色；⑤ 管理员页的滚动/读历史状态仍读管理器。
 */
public class GmLiveAdminCardStructureTest {

    private static final String GM = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";
    private static final String CARD = "src/main/java/com/linyuan/app/groupchat/GmLiveAdminCard.java";

    private static String gm;
    private static String card;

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

    private static String gm() {
        if (gm == null) gm = read(GM);
        return gm;
    }

    private static String card() {
        if (card == null) card = read(CARD);
        return card;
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

    @Test
    public void hostCoversViewPrimitivesAndIsImplemented() {
        Set<String> names = new LinkedHashSet<String>();
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;")
                .matcher(String.join("\n", body(lines(card()), "   interface Host {")));
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 6, names.size());
        String adapter = String.join("\n", body(lines(gm()), "   private GmLiveAdminCard.Host liveAdminHost() {"));
        for (String name : names) {
            assertTrue("Manager must implement Host." + name + "()", adapter.contains(" " + name + "("));
        }
    }

    @Test
    public void managerNoLongerOwnsAdminViews() {
        String src = gm();
        assertFalse(src.contains("private LinearLayout liveAdminCard;"));
        assertFalse(src.contains("private TextView liveAdminThinkTag;"));
        assertFalse(src.contains("private TextView liveAdminToolTag;"));
        assertFalse(src.contains("private View liveAdminThinkWrap;"));
        assertFalse(src.contains("private View liveAdminToolWrap;"));
        assertFalse(src.contains("private TextView liveAdminThinkBody;"));
        assertFalse(src.contains("private TextView liveAdminToolBody;"));
        assertFalse(src.contains("private StringBuilder liveAdminToolBuf;"));
        assertFalse(src.contains("private TextView liveAdminContentBody;"));
        assertFalse(src.contains("private long liveAdminRoomId;"));
        assertFalse("建卡代码必须已搬走", src.contains("this.liveAdminCard = new LinearLayout"));
        assertFalse("工具着色必须已搬走", src.contains("SpannableString sp = new SpannableString(full);"));
    }

    @Test
    public void managerKeepsUiThreadBoundariesAndScrollPacing() {
        List<String> ls = lines(gm());
        String begin = String.join("\n", body(ls, "   private void beginLiveAdminCard(long roomId) {"));
        assertTrue("建卡要在 UI 线程", begin.contains("this.ui.post(() -> {"));
        assertTrue("建好才贴底", begin.contains("if (liveAdmin().begin(roomId)) {")
                && begin.contains("this.scrollLiveAdminToBottom();"));
        String text = String.join("\n", body(ls, "   private void appendLiveAdminText(long roomId, String delta, boolean isThink) {"));
        assertTrue("增量也要在 UI 线程", text.contains("this.ui.post(() -> {"));
        assertTrue("写入成功才请求跟随", text.contains("if (liveAdmin().appendText(roomId, delta, isThink)) {")
                && text.contains("this.requestAdminScrollFollow();"));
        String tool = String.join("\n", body(ls, "   private void appendLiveAdminTool(long roomId, String line, boolean running) {"));
        assertTrue("工具行同样在 UI 线程", tool.contains("this.ui.post(() -> {"));
        assertTrue(tool.contains("if (liveAdmin().appendTool(roomId, line)) {")
                && tool.contains("this.scrollLiveAdminToBottom();"));
        String clear = String.join("\n", body(ls, "   private void clearLiveAdminCard(long roomId) {"));
        assertTrue(clear.contains("this.ui.post(() -> liveAdmin().clear());"));
        String follow = String.join("\n", body(ls, "   private void requestAdminScrollFollow() {"));
        assertTrue("节流节奏仍留在管理器", follow.contains("LIVE_REPAINT_MS")
                && follow.contains("this.adminScrollPosted"));
    }

    @Test
    public void adminPageReadsCardThroughAccessors() {
        String src = gm();
        assertTrue(src.contains("public LinearLayout liveAdminCard() { return GroupChatManager.this.liveAdmin().card(); }"));
        assertTrue(src.contains("public long liveAdminRoomId() { return GroupChatManager.this.liveAdmin().roomId(); }"));
        assertTrue("容器与滚动条仍归管理器",
                src.contains("public LinearLayout liveAdminContainer() { return GroupChatManager.this.liveAdminContainer; }")
                        && src.contains("public ScrollView liveAdminScroll() { return GroupChatManager.this.liveAdminScroll; }"));
    }

    @Test
    public void beginDetachesAndBuildsFullSkeleton() {
        String src = card();
        String begin = String.join("\n", body(lines(src), "   boolean begin(long roomId) {"));
        assertTrue("先摘上一张卡", begin.indexOf("detach();") < begin.indexOf("this.roomId = roomId;"));
        assertTrue("没有容器就不建卡", begin.contains("if (container == null) return false;"));
        assertTrue(begin.contains("LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);"));
        assertTrue(begin.contains("lp.setMargins(0, host.dp(6), host.dp(30), 0);"));
        assertTrue(begin.contains("container.addView(next, lp);"));
        String build = String.join("\n", body(lines(src), "   private LinearLayout build() {"));
        assertTrue(build.contains("GmLiveMemberCardText.adminThinking()"));
        assertTrue(build.contains("host.sectionTag(GmLiveMemberCardText.thoughtTag()"));
        assertTrue(build.contains("host.sectionTag(GmLiveMemberCardText.toolTag()"));
        assertTrue(build.contains("host.wrapScroll(this.thinkBody, 200)"));
        assertTrue(build.contains("host.wrapScroll(nextTool, 120)"));
        assertTrue(build.contains("host.col(R.color.text)"));
        assertTrue(build.contains("this.contentBody.setTextSize(13.0F);"));
    }

    @Test
    public void appendsGateByRoomAndPresence() {
        String src = card();
        String text = String.join("\n", body(lines(src), "   boolean appendText(long roomId, String delta, boolean isThink) {"));
        assertTrue(text.contains("if (delta == null || delta.isEmpty() || roomId != this.roomId) return false;"));
        assertTrue(text.contains("if (this.card == null) return false;"));
        assertTrue(text.contains("this.thinkTag.setVisibility(0);")
                && text.contains("this.thinkWrap.setVisibility(0);")
                && text.contains("this.thinkBody.append(delta);"));
        assertTrue(text.contains("this.contentBody.append(delta);"));
        String tool = String.join("\n", body(lines(src), "   boolean appendTool(long roomId, String line) {"));
        assertTrue(tool.contains("if (line == null || line.isEmpty() || roomId != this.roomId) return false;"));
        assertTrue(tool.contains("if (this.toolBody == null) return false;"));
        assertTrue(tool.contains("if (this.toolBuf.length() > 0) this.toolBuf.append(\"\\n\");"));
        assertTrue(tool.contains("renderTool();"));
    }

    @Test
    public void toolRenderingKeepsFallbackCountAndColoring() {
        String tool = String.join("\n", body(lines(card()), "   private void renderTool() {"));
        assertTrue(tool.contains("AiClient.isFallbackLine(ln)"));
        assertTrue(tool.contains("GmLiveMemberCardText.fallbackCount(fb, n)"));
        assertTrue(tool.contains("host.col(fb > 0 ? R.color.accentBright : R.color.searchAccent)"));
        assertTrue(tool.contains("new ForegroundColorSpan(host.col(R.color.accentBright))"));
        assertTrue(tool.contains("starts[n] = sb.length(); isFb[n] = isFallback; ++n;"));
        assertTrue("空工具段要清正文", tool.contains("this.toolBody.setText(\"\");"));
        assertTrue("前缀仍剥三种标记",
                tool.contains("replaceFirst(\"^\\\\[FB\\\\]\\\\s*\", \"\")")
                        && tool.contains("replaceFirst(\"^\\\\[TQ\\\\]\\\\s*\", \"\")")
                        && tool.contains("replaceFirst(\"^\\\\[API\\\\]\\\\s*\", \"\")"));
    }

    @Test
    public void clearResetsAllFieldsAndDetachOnlyRemovesCard() {
        String src = card();
        String clear = String.join("\n", body(lines(src), "   void clear() {"));
        assertTrue(clear.contains("detach();"));
        for (String field : new String[] {
                "this.thinkBody = null;", "this.toolBody = null;", "this.thinkTag = null;",
                "this.toolTag = null;", "this.thinkWrap = null;", "this.toolWrap = null;",
                "this.contentBody = null;", "this.toolBuf.setLength(0);" }) {
            assertTrue("clear 必须复位 " + field, clear.contains(field));
        }
        String detach = String.join("\n", body(lines(src), "   void detach() {"));
        assertTrue(detach.contains("parent.removeView(this.card);"));
        assertTrue(detach.contains("this.card = null;"));
        assertFalse("detach 不动正文", detach.contains("this.thinkBody = null;"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("GmLiveAdminCard.java must be LF", card().contains("\r\n"));
        assertTrue("GroupChatManager.java must stay CRLF", gm().contains("\r\n"));
    }
}