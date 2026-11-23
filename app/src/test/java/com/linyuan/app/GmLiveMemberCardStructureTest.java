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
 * 第 348 轮：群聊「成员正在发言」实时卡片从 GroupChatManager 外提到
 * {@code groupchat/GmLiveMemberCard}。
 *
 * <p>锁住：① 卡片的 11 个视图字段与名字都归新类所有；② 管理器只保留缓冲区读取与
 * 「重建后立刻重绘」的接线；③ 思考/正文按「发言：」切分并合并、工具行仍统计降级条数并逐行着色；
 * ④ 切人/清轮/退出三条路径都从父容器摘卡。
 */
public class GmLiveMemberCardStructureTest {

    private static final String GM = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";
    private static final String CARD = "src/main/java/com/linyuan/app/groupchat/GmLiveMemberCard.java";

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

    private static int occurrences(String text, String needle) {
        int n = 0, at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }

    @Test
    public void hostCoversViewPrimitivesAndIsImplemented() {
        Set<String> names = new LinkedHashSet<String>();
        Matcher p = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;()]*\\)\\s*;")
                .matcher(String.join("\n", body(lines(card()), "   interface Host {")));
        while (p.find()) names.add(p.group(1));
        assertEquals("Host method set changed: " + names, 6, names.size());
        String adapter = String.join("\n", body(lines(gm()), "   private GmLiveMemberCard.Host liveCardHost() {"));
        for (String name : names) {
            assertTrue("Manager must implement Host." + name + "()", adapter.contains(" " + name + "("));
        }
    }

    @Test
    public void managerNoLongerOwnsCardViews() {
        String src = gm();
        assertFalse(src.contains("private LinearLayout liveMemberCard;"));
        assertFalse(src.contains("private TextView liveMemberThought;"));
        assertFalse(src.contains("private TextView liveMemberSpeech;"));
        assertFalse(src.contains("private String liveMemberName;"));
        assertFalse(src.contains("private TextView liveMemberThoughtTag;"));
        assertFalse(src.contains("private TextView liveMemberToolTag;"));
        assertFalse(src.contains("private TextView liveMemberSpeechTag;"));
        assertFalse(src.contains("private TextView liveMemberTool;"));
        assertFalse(src.contains("private View liveMemberThoughtWrapper;"));
        assertFalse(src.contains("private View liveMemberToolWrapper;"));
        assertFalse(src.contains("private View liveMemberSpeechWrapper;"));
        assertFalse("建卡代码必须已搬走", src.contains("this.liveMemberCard = new LinearLayout"));
    }

    @Test
    public void managerKeepsBufferReadAndRebuildRepaintWiring() {
        List<String> ls = lines(gm());
        String ensure = String.join("\n", body(ls, "   private void ensureLiveMemberCard(String name, String avatar) {"));
        assertTrue("切人要先清缓冲区", ensure.contains("if (roleChanged) {")
                && ensure.contains("RoomLiveBuf b = this.liveBufs.get(this.viewRoomId);")
                && ensure.contains("if (b != null) clearBuf(b);"));
        assertTrue("只有真的重建了卡片才立刻重绘",
                ensure.contains("if (liveCard().ensure(name, avatar)) {")
                        && ensure.contains("this.repaintLiveFromBuffers();"));
        String repaint = String.join("\n", body(ls, "   private void repaintLiveFromBuffers() {"));
        assertTrue(repaint.contains("String think = buf == null ? \"\" : buf.thought.toString();"));
        assertTrue(repaint.contains("String tool = buf == null ? \"\" : buf.tool.toString();"));
        assertTrue(repaint.contains("String all = buf == null ? \"\" : buf.content.toString();"));
        assertTrue(repaint.contains("liveCard().render(think, tool, all);"));
        assertTrue("名字回退也走新类", gm().contains("buf.memberName : liveCard().name();"));
    }

    @Test
    public void detachPathsRemoveFromParent() {
        String src = gm();
        assertEquals("切人 / 丢轮 / 清轮三条路径都要摘卡", 3, occurrences(src, "liveCard().detachFromParent();"));
        String detach = String.join("\n", body(lines(gm()), "   private void detachLiveMemberCard() {"));
        assertTrue(detach.contains("liveCard().detach();"));
    }

    @Test
    public void cardKeepsSectionsAndMergeRules() {
        String src = card();
        assertTrue(src.contains("private LinearLayout card;"));
        assertTrue(src.contains("private TextView thought;"));
        assertTrue(src.contains("private TextView tool;"));
        assertTrue(src.contains("private TextView speech;"));
        assertTrue(src.contains("private String name;"));
        assertTrue("先按「发言：」再按半角冒号找切点",
                src.contains("findLineStartMarker(all, \"发言：\")")
                        && src.contains("findLineStartMarker(all, \"发言:\")"));
        assertTrue("思考前缀要剥掉", src.contains("replaceFirst(\"^\\\\s*思考\\\\s*[:：]\", \"\")"));
        assertTrue("思考与正文的合并规则", src.contains(
                "String mergedThink = think.isEmpty() ? contentThink\n                 : (contentThink.isEmpty() ? think : think + contentThink);"));
        assertTrue("两个正文段先刷，再刷工具段",
                src.indexOf("setSection(this.thoughtTag") < src.indexOf("setSection(this.speechTag")
                        && src.indexOf("setSection(this.speechTag") < src.indexOf("setToolSection(tool);"));
    }

    @Test
    public void toolSectionKeepsFallbackCountAndColoring() {
        String src = card();
        String tool = String.join("\n", body(lines(src), "   private void setToolSection(String tool) {"));
        assertTrue(tool.contains("AiClient.isFallbackLine(ln)"));
        assertTrue(tool.contains("GmLiveMemberCardText.fallbackCount(fb, total)"));
        assertTrue(tool.contains("host.col(fb > 0 ? R.color.accentBright : R.color.searchAccent)"));
        assertTrue(tool.contains("new ForegroundColorSpan(host.col(R.color.accentBright))"));
        assertTrue(tool.contains("starts[n] = sb.length(); isFb[n] = fb; ++n;"));
        assertTrue("空工具段要清正文", tool.contains("body.setText(\"\");"));
    }

    @Test
    public void ensureBuildsFullCardAndDetachClearsName() {
        String src = card();
        String ensure = String.join("\n", body(lines(src), "   boolean ensure(String name, String avatar) {"));
        assertTrue(ensure.contains("\"\\ud83e\\udd16\""));
        assertTrue(ensure.contains("GmLiveMemberCardText.typingSuffix()"));
        assertTrue(ensure.contains("host.sectionTag(GmLiveMemberCardText.thoughtTag()"));
        assertTrue(ensure.contains("host.sectionTag(GmLiveMemberCardText.toolTag()"));
        assertTrue(ensure.contains("host.sectionTag(GmLiveMemberCardText.replyTag()"));
        assertTrue(ensure.contains("host.wrapScroll(this.thought, 110)"));
        assertTrue(ensure.contains("host.wrapScroll(this.tool, 120)"));
        assertTrue(ensure.contains("host.wrapScroll(this.speech, 200)"));
        assertTrue(ensure.contains("list.addView(this.card);"));
        assertTrue("重建才返回 true", ensure.contains("return true;"));
        String detach = String.join("\n", body(lines(src), "   void detach() {"));
        assertTrue(detach.contains("this.card = null;"));
        assertTrue(detach.contains("this.name = null;"));
    }

    @Test
    public void fileEndingsMatchHouseStyle() {
        assertFalse("GmLiveMemberCard.java must be LF", card().contains("\r\n"));
        assertTrue("GroupChatManager.java must stay CRLF", gm().contains("\r\n"));
    }
}