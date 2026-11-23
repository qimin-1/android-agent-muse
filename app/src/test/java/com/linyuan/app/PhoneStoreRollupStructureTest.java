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
 * 锁住第 286 轮对 PhoneStore.rollupAndPrunePhone 的拆分：原来 64 行里「开事务 → 把过期 15 分钟桶按天+应用
 * 并进 phone_days → 删掉桶 → 按保留期清理五张表 → 提交」连读，现在归档与清理各成一个方法，事务边界留在主方法。
 *
 * <p>手机感知的归档是省空间的闸门：bucket 的 key 必须是「天 + \u0001 + 应用」，upsert 必须先查再 UPDATE/INSERT，
 * 各表保留期都要过 Math.max（小时/天兜底），events 与 notifications 还要按条数留；整段必须在一个事务里，
 * 失败只记「归档/清理手机感知失败: 」不抛。
 */
public class PhoneStoreRollupStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/PhoneStore.java";

    private static final String SIG = "    void rollupAndPrunePhone(long bucketsKeepMs, long daysKeepMs, long callsKeepMs,";

    private static final String SIG_ROLLUP = "    private void rollupBucketsIntoDays(SQLiteDatabase wdb, java.text.SimpleDateFormat df, long bucketCut) {";

    private static final String SIG_PRUNE = "    private void prunePhoneTables(SQLiteDatabase wdb, java.text.SimpleDateFormat df, long now,";

    private static final String[] MAIN = {
            "try {",
            "long now = System.currentTimeMillis();",
            "long bucketCut = now - Math.max(bucketsKeepMs, 3600000L);",
            "java.text.SimpleDateFormat df = new java.text.SimpleDateFormat(\"yyyy-MM-dd\", java.util.Locale.US);",
            "SQLiteDatabase wdb = db.getWritableDatabase();",
            "wdb.beginTransaction();",
            "try {",
            "rollupBucketsIntoDays(wdb, df, bucketCut);",
            "prunePhoneTables(wdb, df, now, daysKeepMs, callsKeepMs, notifKeepMs, keepEvents, notifMaxRows);",
            "wdb.setTransactionSuccessful();",
            "} finally {",
            "wdb.endTransaction();",
            "}",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_DB\", PhoneStoreText.rollupFailed(e.getMessage()));",
            "}",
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
        fail("PhoneStore.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyKeepsTheTransactionBoundary() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("rollupAndPrunePhone must stay small (was 64 lines): " + b.size(), b.size() <= 26);
        assertEquals("rollup statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerRunsSql() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not query", all.contains("rawQuery"));
        assertFalse("main must not delete rows", all.contains("wdb.delete("));
        assertFalse("main must not exec sql", all.contains("execSQL("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ROLLUP, SIG_PRUNE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rollupKeepsKeyUpsertAndDelete() {
        String b = bodyText(SIG_ROLLUP);
        assertTrue(b.contains("String key = day + \"\u0001\" + (app == null ? PhoneStoreText.unknownApp() : app);"));
        assertTrue(b.contains("int cut = e.getKey().indexOf('\u0001');"));
        assertTrue(b.contains("\"SELECT 1 FROM phone_days WHERE day=? AND app=? LIMIT 1\""));
        assertTrue(b.contains("wdb.execSQL(\"UPDATE phone_days SET fg_ms=fg_ms+?, switches=switches+?,\""));
        assertTrue(b.contains("wdb.insert(\"phone_days\", null, cv);"));
        assertTrue(b.contains("wdb.delete(\"phone_buckets\", \"bucket_ts<?\""));
    }

    @Test
    public void pruneKeepsAllFiveTablesAndCaps() {
        String b = bodyText(SIG_PRUNE);
        assertTrue(b.contains("wdb.delete(\"phone_days\", \"day<?\""));
        assertTrue(b.contains("wdb.delete(\"phone_calls\", \"ts<?\""));
        assertTrue(b.contains("wdb.delete(\"phone_snapshots\", \"bucket_ts<?\""));
        assertTrue(b.contains("DELETE FROM phone_events WHERE id NOT IN"));
        assertTrue(b.contains("Math.max(1, keepEvents)"));
        assertTrue(b.contains("wdb.delete(\"phone_notifications\", \"ts<?\""));
        assertTrue(b.contains("Math.max(1, notifMaxRows)"));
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
        fail("PhoneStore.java not found");
    }
}