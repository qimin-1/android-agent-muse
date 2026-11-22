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
 * 锁住第 322 轮对 GroupChatManager.adminApplyBasicInfo 的拆分：原来 55 行把「校验 ids、解析 id 集合、读写注入
 * 状态、收集标题、算增删条数、拼说明、写系统消息、回执 JSON」全放在一个 try 里。
 *
 * <p>注入契约：ids 缺省报错并提示「读到的 id 以逗号分隔传入」与「显式传空串清空」；解析时只收正整数、非法项
 * 静默跳过；先把集合写库再统计新增/移除；标题用「、」连接，库里不存在的 id 单独提示；空集合表示清空公告；
 * 说明会作为系统消息入库并触发重绘，回执里带 injected_count。
 */
public class GroupChatManagerApplyBasicInfoStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG = "   private String adminApplyBasicInfo(long roomId, org.json.JSONObject args) {";

    private static final String SIG_PARSE = "   private java.util.Set<Long> parseIdSet(String idsStr) {";

    private static final String SIG_COLLECT = "   private int collectBasicInfoNames(java.util.Set<Long> want, StringBuilder names) {";

    private static final String SIG_NOTE = "   private String basicInfoNote(java.util.Set<Long> want, int matched, StringBuilder names, int added, int removed) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GroupChatManager.java not found from " + new File("").getAbsolutePath());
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
        assertTrue("adminApplyBasicInfo must stay small (was 55 lines): " + b.size(), b.size() <= 32);
        String compact = String.join("\n", String.join("\n", b).trim().split("\\s*\n\\s*"));
        String[] order = {
                "if (args == null || !args.has(\"ids\")) {",
                "String idsStr = args.optString(\"ids\", \"\").trim();",
                "java.util.Set<Long> want = parseIdSet(idsStr);",
                "this.db.setInjectedBasicInfoIds(roomId, want);",
                "int matched = collectBasicInfoNames(want, names);",
                "for (Long id : want) if (!before.contains(id)) ++added;",
                "String note = basicInfoNote(want, matched, names, added, removed);",
                "this.db.insertGmMessage(roomId, 0L, \"系统\"",
                "this.ui.post(this::renderChat);",
                ".put(\"injected_count\", matched)",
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
    public void mainNoLongerParsesOrDescribes() {
        String all = bodyText(SIG);
        assertFalse("main must not parse ids", all.contains("Long.parseLong"));
        assertFalse("main must not build names", all.contains("names.append("));
        assertFalse("main must not explain unknowns", all.contains("在基础信息库里不存在"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PARSE, SIG_COLLECT, SIG_NOTE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void parseKeepsPositiveOnly() {
        String b = bodyText(SIG_PARSE);
        assertTrue(b.contains("java.util.Set<Long> want = new java.util.HashSet<>();"));
        assertTrue(b.contains("for (String p : idsStr.split(\",\")) {"));
        assertTrue(b.contains("try { long v = Long.parseLong(p.trim()); if (v > 0) want.add(v); }"));
        assertTrue(b.contains("catch (Exception ignored) { }"));
        assertTrue(b.contains("return want;"));
    }

    @Test
    public void collectKeepsJoinAndCount() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("for (AppDatabase.GmBasicInfo b : this.db.listGmBasicInfo()) {"));
        assertTrue(b.contains("if (!want.contains(b.id)) continue;"));
        assertTrue(b.contains("++matched;"));
        assertTrue(b.contains("names.append(\"、\");"));
        assertTrue(b.contains("names.append(b.title == null ? \"\" : b.title.trim());"));
        assertTrue(b.contains("return matched;"));
    }

    @Test
    public void noteKeepsEmptyAndSummary() {
        String b = bodyText(SIG_NOTE);
        assertTrue(b.contains("String unknownNote = want.size() > matched"));
        assertTrue(b.contains("在基础信息库里不存在"));
        assertTrue(b.contains("read_basic_info 核对后重传"));
        assertTrue(b.contains("if (want.isEmpty()) {"));
        assertTrue(b.contains("管理员已清空本群的基础信息公告。"));
        assertTrue(b.contains("本次新增 "));
        assertTrue(b.contains("return note;"));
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
        fail("GroupChatManager.java not found");
    }
}