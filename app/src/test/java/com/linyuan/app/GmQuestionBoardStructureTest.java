package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 328 轮把问题板三个方法从 GroupChatManager 搬进 GmQuestionBoard：buildQuestionBoard（未答 + 已答
 * 两节，带权威说明与计数）、firstUserAsk（用户第一句有效发言）、findPendingVisionMessage（最近 100 条里找
 * 还没识别的带图消息）。
 *
 * <p>契约：问题板只认 ask_user 正式登记过的题（正文里自称提问不算），已答的带 ✔ 并提示不要重复问；
 * 读库失败一律按空处理，不因问题板把一轮讨论卡死。
 */
public class GmQuestionBoardStructureTest {

    private static final String MGR_REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String FAC_REL = "src/main/java/com/linyuan/app/groupchat/GmQuestionBoard.java";

    private static final String MGR_BOARD = "   private String buildQuestionBoard(long roomId, boolean forTool) {";

    private static final String MGR_FIRST = "   private String firstUserAsk(List<AppDatabase.GmMessage> msgs) {";

    private static final String MGR_VISION = "   private AppDatabase.GmMessage findPendingVisionMessage(long roomId) {";

    private static List<String> cacheMgr;

    private static List<String> cacheFac;

    private static synchronized List<String> managerLines() {
        if (cacheMgr == null) cacheMgr = readLines(MGR_REL);
        return cacheMgr;
    }

    private static synchronized List<String> factoryLines() {
        if (cacheFac == null) cacheFac = readLines(FAC_REL);
        return cacheFac;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void managerKeepsThreeDelegates() {
        List<String> m = managerLines();
        assertTrue(body(m, MGR_BOARD).contains("return questionBoard().buildQuestionBoard(roomId, forTool);"));
        assertTrue(body(m, MGR_FIRST).contains("return GmQuestionBoard.firstUserAsk(msgs);"));
        assertTrue(body(m, MGR_VISION).contains("return questionBoard().findPendingVisionMessage(roomId);"));
        assertTrue(m.contains("   private GmQuestionBoard questionBoard;"));
        assertTrue(body(m, "   private GmQuestionBoard questionBoard() {")
                .contains("this.questionBoard = new GmQuestionBoard(this.db);"));
    }

    @Test
    public void managerNoLongerHoldsTheBoardText() {
        String all = String.join("\n", managerLines());
        assertFalse("board header moved", all.contains("【提问公告栏（官方，唯一权威）"));
        assertFalse("board authority paragraph moved", all.contains("只有本栏列出的问题才是真实存在的提问"));
        assertFalse("answered marker moved", all.contains("✔ "));
    }

    @Test
    public void factoryKeepsAllThreeInOrder() {
        List<String> f = factoryLines();
        int b = at(f, "   String buildQuestionBoard(long roomId, boolean forTool) {");
        int u = at(f, "   static String firstUserAsk(List<AppDatabase.GmMessage> msgs) {");
        int v = at(f, "   AppDatabase.GmMessage findPendingVisionMessage(long roomId) {");
        assertTrue(b < u && u < v);
        assertTrue(String.join("\n", f).contains("final class GmQuestionBoard {"));
    }

    @Test
    public void boardKeepsCountsAndAuthority() {
        String b = body(factoryLines(), "   String buildQuestionBoard(long roomId, boolean forTool) {");
        assertTrue(b.contains("try { unanswered = this.db.listGmUnansweredQuestions(roomId); } catch (Exception ignored) { }"));
        assertTrue(b.contains("if (it.answer == null || it.answer.trim().isEmpty()) continue;"));
        assertTrue(b.contains("int pendingCount = unanswered == null ? 0 : unanswered.size();"));
        assertTrue(b.contains("bb.append(\"【提问公告栏（官方，唯一权威）｜待答 \")"));
        assertTrue(b.contains("bb.append(\"（**只有本栏列出的问题才是真实存在的提问**"));
        assertTrue(b.contains("if (pendingCount > 0) {"));
        assertTrue(b.contains("bb.append(\"待答：（无）——所有已正式提交的提问都已得到用户回答，没有悬空的问题。"));
        assertTrue(b.contains("if (!answeredList.isEmpty()) {"));
        assertTrue(b.contains("bb.append(\"  - ✔ \")"));
        assertTrue(b.contains("return bb.toString();"));
    }

    @Test
    public void firstAskKeepsSpeakerAndStrip() {
        String b = body(factoryLines(), "   static String firstUserAsk(List<AppDatabase.GmMessage> msgs) {");
        assertTrue(b.contains("if (msgs == null) return \"\";"));
        assertTrue(b.contains("if (GmShellText.selfRole().equals(m.speaker)) {"));
        assertTrue(b.contains("String s = AiClient.stripMarkersPublic(m.content).trim();"));
        assertTrue(b.contains("if (!s.isEmpty()) return s;"));
    }

    @Test
    public void visionLookupKeepsWindowAndNull() {
        String b = body(factoryLines(), "   AppDatabase.GmMessage findPendingVisionMessage(long roomId) {");
        assertTrue(b.contains("List<AppDatabase.GmMessage> msgs = this.db.listGmMessages(roomId, 100);"));
        assertTrue(b.contains("int idx = GmImageVision.pendingVisionIndex(speakers, contents);"));
        assertTrue(b.contains("return idx < 0 ? null : msgs.get(idx);"));
    }

    @Test
    public void factoryOnlyNeedsTheDatabase() {
        String all = String.join("\n", factoryLines());
        assertTrue(all.contains("private final AppDatabase db;"));
        assertFalse(all.contains("this.settings"));
        assertFalse(all.contains("this.host"));
        assertFalse(all.contains("this.ui"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{MGR_REL, FAC_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}