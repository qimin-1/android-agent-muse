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
 * 锁住第 317 轮对 GmContextText.board 的拆分：原来 58 行把「算自己排第几、逐人拼名牌与状态、拼三段说明」
 * 都放在一个方法里，现在自己位次、名牌、状态、说明各成一个方法。
 *
 * <p>发言板契约：只有 active 且未离场的人上榜；自己的名牌后面标「←就是你」；状态优先级为
 * 本轮不发言 &gt; 已发言 &gt; 现在轮到你 &gt; 本轮未发言（排在你自己前面的人）&gt; 还没轮到；选择不发言的人
 * 名字汇进 silent 并附在板末；minorityPhase 且有人离场时追加「另有 N 位已确认的角色本轮不参与」。
 */
public class GmContextTextBoardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmContextText.java";

    private static final String SIG = "   static Board board(List<AppDatabase.GmMember> ordered,";

    private static final String SIG_POS = "   private static int selfBoardPos(List<AppDatabase.GmMember> ordered, Set<Long> left, long selfId) {";

    private static final String SIG_ENTRY = "   private static void appendBoardEntry(StringBuilder board, int boardPos, AppDatabase.GmMember mm,";

    private static final String SIG_STATE = "   private static String boardState(AppDatabase.GmMember mm, Set<Long> passed, Set<Long> spoke,";

    private static final String SIG_NOTES = "   private static void appendBoardNotes(StringBuilder sb, int selfPos, int boardPos, List<String> silent,";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GmContextText.java not found from " + new File("").getAbsolutePath());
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainStaysSmallAndKeepsOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("board must stay small (was 58 lines): " + b.size(), b.size() <= 24);
        String compact = String.join("\n", String.join("\n", b).trim().split("\\s*\n\\s*"));
        String[] order = {
                "if (ordered == null || ordered.isEmpty()) return new Board(\"\", 0, 0, new ArrayList<>());",
                "int selfPos = selfBoardPos(ordered, left, selfId);",
                "for (AppDatabase.GmMember mm : ordered) {",
                "appendBoardEntry(board, boardPos, mm, selfId);",
                "String state = boardState(mm, passed, spoke, selfId, selfPos, boardPos);",
                "if (passed.contains(mm.id)) silent.add(mm.name);",
                "appendBoardNotes(sb, selfPos, boardPos, silent, left, minorityPhase);",
                "return new Board(sb.toString(), Math.max(selfPos, 0), boardPos, silent);",
        };
        int prev = -1;
        for (String step : order) {
            int at = compact.indexOf(step);
            assertTrue("step missing: " + step, at >= 0);
            assertTrue("step out of order: " + step, at > prev);
            prev = at;
        }
    }

    @Test
    public void mainNoLongerBuildsNamesOrStates() {
        String all = bodyText(SIG);
        assertFalse("main must not print name plates", all.contains("mm.avatar"));
        assertFalse("main must not decide states", all.contains("本轮不发言"));
        assertFalse("main must not append notes", all.contains("pull_expert"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_POS, SIG_ENTRY, SIG_STATE, SIG_NOTES}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void selfPosKeepsCountingRules() {
        String b = bodyText(SIG_POS);
        assertTrue(b.contains("int selfPos = -1;"));
        assertTrue(b.contains("int counted = 0;"));
        assertTrue(b.contains("if (!mm.active) continue;"));
        assertTrue(b.contains("if (left.contains(mm.id)) continue;"));
        assertTrue(b.contains("++counted;"));
        assertTrue(b.contains("if (mm.id == selfId) { selfPos = counted; break; }"));
        assertTrue(b.contains("return selfPos;"));
    }

    @Test
    public void entryKeepsPlateFormat() {
        String b = bodyText(SIG_ENTRY);
        assertTrue(b.contains("board.append(boardPos).append(\". \").append(mm.avatar == null ? \"\" : mm.avatar).append(mm.name);"));
        assertTrue(b.contains("if (mm.roleDesc != null && !mm.roleDesc.trim().isEmpty()) {"));
        assertTrue(b.contains("board.append(\"(\").append(mm.roleDesc.trim()).append(\")\");"));
        assertTrue(b.contains("if (mm.id == selfId) board.append(\" ←就是你\");"));
    }

    @Test
    public void stateKeepsPriorityOrder() {
        String b = bodyText(SIG_STATE);
        assertTrue(b.contains("String state;"));
        assertTrue(b.contains("if (passed.contains(mm.id)) {"));
        assertTrue(b.contains("state = \"本轮不发言\";"));
        assertTrue(b.contains("} else if (spoke.contains(mm.id)) {"));
        assertTrue(b.contains("state = \"已发言\";"));
        assertTrue(b.contains("} else if (mm.id == selfId) {"));
        assertTrue(b.contains("state = \"现在轮到你\";"));
        assertTrue(b.contains("} else if (selfPos > 0 && boardPos < selfPos) {"));
        assertTrue(b.contains("state = \"本轮未发言\";"));
        assertTrue(b.contains("state = \"还没轮到\";"));
        assertTrue(b.contains("return state;"));
        assertFalse("silent bookkeeping belongs to the caller", b.contains("silent.add"));
    }

    @Test
    public void notesKeepAllHints() {
        String b = bodyText(SIG_NOTES);
        assertTrue(b.contains("（你排第 "));
        assertTrue(b.contains(" 位；你后面还有 "));
        assertTrue(b.contains("**还没轮到**"));
        assertTrue(b.contains("本轮已选择不发言："));
        assertTrue(b.contains("GmText.joinNames(silent, 12)"));
        assertTrue(b.contains("发言前先看别人负责什么"));
        assertTrue(b.contains("pull_expert"));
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
        fail("GmContextText.java not found");
    }
}