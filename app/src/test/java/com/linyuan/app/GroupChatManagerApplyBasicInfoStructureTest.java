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
 * 锁住 V3-032 对基础信息公告的归属：读写实现整体搬到 `groupchat/GmBasicInfoOps`，
 * `GroupChatManager` 只留两行委托。
 *
 * <p>注入契约不变：ids 缺省报错；解析只收正整数；先写集合再统计增删；标题用「、」连接，
 * 库里不存在的 id 单独提示；说明落系统消息并触发重绘；回执带 injected_count。
 */
public class GroupChatManagerApplyBasicInfoStructureTest {

    private static final String GCM = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String OPS = "src/main/java/com/linyuan/app/groupchat/GmBasicInfoOps.java";

    private static final String GCM_APPLY =
            "   private String adminApplyBasicInfo(long roomId, org.json.JSONObject args) {";

    private static final String GCM_READ = "   private String adminReadBasicInfo(long roomId) {";

    private static final String OPS_APPLY =
            "    static String apply(GroupChatManager m, long roomId, JSONObject args) {";

    private static final String OPS_READ = "    static String read(AppDatabase db, long roomId) {";

    private static final String OPS_COLLECT =
            "    private static int collectNames(AppDatabase db, Set<Long> want, StringBuilder names) {";

    private static List<String> cacheGcm;

    private static List<String> cacheOps;

    private static synchronized List<String> gcmLines() {
        if (cacheGcm == null) cacheGcm = read("GroupChatManager.java", GCM);
        return cacheGcm;
    }

    private static synchronized List<String> opsLines() {
        if (cacheOps == null) cacheOps = read("GmBasicInfoOps.java", OPS);
        return cacheOps;
    }

    private static List<String> read(String name, String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(name + " not found from " + new File("").getAbsolutePath());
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

    private static String bodyText(List<String> lines, String sig) {
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void managerOnlyDelegatesForBothActions() {
        List<String> apply = bodyAt(gcmLines(), signatureAt(gcmLines(), GCM_APPLY));
        assertEquals("apply 只留一行委托", 1, nonBlank(apply));
        assertTrue(String.join("\n", apply).contains("return GmBasicInfoOps.apply(this, roomId, args);"));

        List<String> read = bodyAt(gcmLines(), signatureAt(gcmLines(), GCM_READ));
        assertEquals("read 只留一行委托", 1, nonBlank(read));
        assertTrue(String.join("\n", read).contains("return GmBasicInfoOps.read(this.db, roomId);"));
    }

    @Test
    public void managerNoLongerParsesBuildsOrExplains() {
        String all = String.join("\n", gcmLines());
        assertFalse("解析已搬走", all.contains("com.linyuan.app.core.IdSetText.parse(idsStr)"));
        assertFalse("拼标题的收集器已搬走", all.contains("private int collectBasicInfoNames("));
        assertFalse("未命中提示已搬走", all.contains("在基础信息库里不存在"));
        assertFalse("清单拼装已搬走", all.contains("{\\\"basic_info\\\":["));
    }

    @Test
    public void opsApplyKeepsTheOriginalOrder() {
        List<String> b = bodyAt(opsLines(), signatureAt(opsLines(), OPS_APPLY));
        assertTrue("apply 不应重新膨胀", b.size() <= 48);
        String compact = String.join("\n", String.join("\n", b).trim().split("\\s*\n\\s*"));
        String[] order = {
                "if (args == null || !args.has(\"ids\")) {",
                "String idsStr = args.optString(\"ids\", \"\").trim();",
                "Set<Long> want = com.linyuan.app.core.IdSetText.parse(idsStr);",
                "Set<Long> before = m.db.getInjectedBasicInfoIds(roomId);",
                "m.db.setInjectedBasicInfoIds(roomId, want);",
                "int matched = collectNames(m.db, want, names);",
                "++added;",
                "++removed;",
                "String note = GmAdminNotices.basicInfoNote(want.size(), matched,",
                "m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole()",
                "m.ui.post(m::renderChat);",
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
    public void opsReadKeepsBothListsAndTheHint() {
        String b = bodyText(opsLines(), OPS_READ);
        assertTrue(b.contains("{\\\"basic_info\\\":["));
        assertTrue(b.contains("db.listGmBasicInfo()"));
        assertTrue(b.contains("db.getInjectedBasicInfoIds(roomId)"));
        assertTrue(b.contains("GmAdminJson.basicInfo("));
        assertTrue(b.contains("db.searchGmQaRooms(\"\", 100)"));
        assertTrue(b.contains("if (b.roomId == roomId) {"));
        assertTrue(b.contains("GmAdminJson.demand("));
        assertTrue(b.contains("GmAdminJson.hintField()"));
    }

    @Test
    public void opsCollectKeepsJoinAndCount() {
        String b = bodyText(opsLines(), OPS_COLLECT);
        assertTrue(b.contains("for (AppDatabase.GmBasicInfo b : db.listGmBasicInfo()) {"));
        assertTrue(b.contains("if (!want.contains(b.id)) {"));
        assertTrue(b.contains("++matched;"));
        assertTrue(b.contains("names.append(GmIcons.separator());"));
        assertTrue(b.contains("names.append(b.title == null ? \"\" : b.title.trim());"));
        assertTrue(b.contains("return matched;"));
    }

    @Test
    public void opsKeepsTheUnknownIdExplanationOutOfTheNoteBuilder() {
        String all = String.join("\n", opsLines());
        assertTrue(all.contains("GmAdminNotices.basicInfoNote(want.size(), matched,"));
        assertFalse("说明文案仍归 GmAdminNotices", all.contains("管理员已清空本群的基础信息公告。"));
        assertFalse(all.contains("String unknownNote = want.size() > matched"));
    }

    @Test
    public void bothFilesKeepOneConsistentLineEnding() {
        assertLineEndings("GroupChatManager.java", GCM);
        assertLineEndings("GmBasicInfoOps.java", OPS);
    }

    private static void assertLineEndings(String name, String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals(name + ": no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals(name + ": no stray CR when LF is used", 0,
                            text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
    }

    private static int nonBlank(List<String> lines) {
        int n = 0;
        for (String s : lines) if (!s.trim().isEmpty()) n++;
        return n;
    }
}