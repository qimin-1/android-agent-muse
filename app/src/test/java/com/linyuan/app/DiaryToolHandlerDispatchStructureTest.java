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
 * 锁住第 283 轮对 DiaryToolHandler.handle 的拆分：原来 55 行里 save/list/read 三个分支各自连做「取参 →
 * 校验 → 读库 → 组 JSON」，现在三个动作各成一个方法，handle 只剩 action 归一与三分支分发。
 *
 * <p>日记是用户亲口讲的事整理成文后唯一的落库入口：content 空必须拒绝（不能存空日记）、同名自动接在后面
 * （`appended=true` 并回报总字数）、标题为空用「yyyy年M月d日」、写入失败报「写入失败」；read 找不到标题要
 * 提示先 list。
 */
public class DiaryToolHandlerDispatchStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/DiaryToolHandler.java";

    private static final String SIG = "    public static String handle(Host host, JSONObject args) throws Exception {";

    private static final String SIG_SAVE = "    private static String saveDiary(AppDatabase db, JSONObject args) throws Exception {";

    private static final String SIG_LIST = "    private static String listDiaries(AppDatabase db) throws Exception {";

    private static final String SIG_READ = "    private static String readDiary(AppDatabase db, JSONObject args) throws Exception {";

    private static final String[] MAIN = {
            "String action = args == null ? \"\" : args.optString(\"action\", \"\").trim();",
            "if (action.isEmpty()) action = \"save\";",
            "AppDatabase db = host.db();",
            "if (\"save\".equals(action)) return saveDiary(db, args);",
            "if (\"list\".equals(action)) return listDiaries(db);",
            "if (\"read\".equals(action)) return readDiary(db, args);",
            "return err(DiaryToolText.actionInvalid());",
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
        fail("DiaryToolHandler.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDispatchesTheThreeActions() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handle must stay small (was 55 lines): " + b.size(), b.size() <= 12);
        assertEquals("diary dispatch changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerTouchesTheDatabase() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not query diaries", all.contains("findDiaryIdByTitle"));
        assertFalse("main must not list diaries", all.contains("listDiaryEntries"));
        assertFalse("main must not build json", all.contains("new JSONObject()"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SAVE, SIG_LIST, SIG_READ}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void saveKeepsEmptyGuardAndAppendRule() {
        String b = bodyText(SIG_SAVE);
        assertTrue(b.contains("if (content.isEmpty()) {"));
        assertTrue(b.contains("return err(DiaryToolText.emptyContent());"));
        assertTrue(b.contains("new SimpleDateFormat(DiaryToolText.defaultTitlePattern(), Locale.CHINA)"));
        assertTrue(b.contains("long exist = db.findDiaryIdByTitle(title);"));
        assertTrue(b.contains("db.appendDiaryEntry(exist, content);"));
        assertTrue(b.contains("DiaryToolText.appended(title, full == null ? 0 : full.length())"));
        assertTrue(b.contains("if (id <= 0) return err(DiaryToolText.writeFailed());"));
        assertTrue(b.contains("db.insertDiaryEntry(title, content);"));
    }

    @Test
    public void listKeepsFormatAndCount() {
        String b = bodyText(SIG_LIST);
        assertTrue(b.contains("new SimpleDateFormat(\"yyyy-MM-dd HH:mm\", Locale.CHINA)"));
        assertTrue(b.contains(".put(\"chars\", e.chars)"));
        assertTrue(b.contains(".put(\"count\", list.size())"));
    }

    @Test
    public void readKeepsBothErrorTexts() {
        String b = bodyText(SIG_READ);
        assertTrue(b.contains("return err(DiaryToolText.readNeedsTitle());"));
        assertTrue(b.contains("return err(DiaryToolText.missing(title));"));
        assertTrue(b.contains(".put(\"content\", full == null ? \"\" : full)"));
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
        fail("DiaryToolHandler.java not found");
    }
}