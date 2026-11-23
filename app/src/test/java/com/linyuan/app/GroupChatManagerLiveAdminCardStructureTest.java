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
 * 第 204 轮锁住的 GroupChatManager.beginLiveAdminCard 拆分，第 349 轮起改为经
 * {@code groupchat/GmLiveAdminCard} 承接：管理器只留「UI 线程 + 建好即贴底」的薄接线，
 * 骨架/字段/工具着色都归新类。
 *
 * <p>管理员实时卡是「思考中…」现场直播的容器：三个折叠区先隐藏、缓冲区清零、正文 13sp、
 * 卡间距 6dp / 右 30dp。任何一处漏掉，用户会看到上一轮内容混进新一轮或卡片贴边。
 */
public class GroupChatManagerLiveAdminCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String CARD = "src/main/java/com/linyuan/app/groupchat/GmLiveAdminCard.java";

    private static final String SIG = "   private void beginLiveAdminCard(long roomId) {";

    private static final String SIG_DETACH = "   void detach() {";

    private static final String SIG_BUILD = "   private LinearLayout build() {";

    private static final String[] MAIN = {
            "this.ui.post(() -> {",
            "if (liveAdmin().begin(roomId)) {",
            "this.scrollLiveAdminToBottom();",
            "}",
            "});",
    };

    private static List<String> gmCache;
    private static List<String> cardCache;

    private static synchronized List<String> sourceLines() {
        if (gmCache != null) return gmCache;
        return gmCache = locate(REL);
    }

    private static synchronized List<String> cardLines() {
        if (cardCache != null) return cardCache;
        return cardCache = locate(CARD);
    }

    private static List<String> locate(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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
        List<String> lines = cardLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyDelegatesAndScrolls() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("beginLiveAdminCard must stay a thin wrapper: " + b.size(), b.size() <= 8);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTheSkeleton() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create the card", all.contains("new LinearLayout("));
        assertFalse("main must not touch think/tool refs", all.contains("liveAdminThinkTag"));
        assertFalse("main must not reset buffers", all.contains("toolBuf.setLength(0)"));
    }

    @Test
    public void cardStepsFollowPipelineOrder() {
        List<String> lines = cardLines();
        int prev = signatureAt(lines, "   boolean begin(long roomId) {");
        for (String sig : new String[]{
                SIG_DETACH,
                "   void clear() {",
                "   boolean appendText(long roomId, String delta, boolean isThink) {",
                "   boolean appendTool(long roomId, String line) {",
                SIG_BUILD,
                "   private void renderTool() {"}) {
            int at = signatureAt(lines, sig);
            assertTrue("card step must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void detachRemovesFromParentAndClearsTheField() {
        String b = bodyText(SIG_DETACH);
        assertTrue(b.contains("if (this.card != null) {"));
        assertTrue(b.contains("this.card.getParent()"));
        assertTrue(b.contains("if (parent != null) parent.removeView(this.card);"));
        assertTrue(b.contains("this.card = null;"));
        String begin = String.join("\n", bodyAt(cardLines(), signatureAt(cardLines(), "   boolean begin(long roomId) {")));
        assertTrue("begin 前先摘旧卡", begin.trim().startsWith("detach();"));
    }

    @Test
    public void skeletonKeepsThreeSectionsAndSizes() {
        String b = bodyText(SIG_BUILD);
        assertTrue(b.contains("LinearLayout card = new LinearLayout(host.activity());"));
        assertTrue(b.contains("card.setOrientation(1);"));
        assertTrue(b.contains("bg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius((float) host.dp(12));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("card.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));"));
        assertTrue(b.contains("GmLiveMemberCardText.adminThinking()"));
        assertTrue(b.contains("GmLiveMemberCardText.thoughtTag()"));
        assertTrue(b.contains("GmLiveMemberCardText.toolTag()"));
        assertTrue(b.contains("this.thinkTag.setVisibility(8);"));
        assertTrue(b.contains("host.wrapScroll(this.thinkBody, 200)"));
        assertTrue(b.contains("host.wrapScroll(nextTool, 120)"));
        assertTrue(b.contains("this.toolBuf.setLength(0);"));
        assertTrue(b.contains("this.contentBody.setTextSize(13.0F);"));
        assertTrue(b.contains("cblp.setMargins(0, host.dp(6), 0, 0);"));
        assertTrue(b.contains("return card;"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("GroupChatManager.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GroupChatManager.java not found");
    }
}