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
 * 锁住第 285 轮对 PhoneStore.phoneAppTotals 的拆分：原来 57 行里「近 7 天桶查询 → 超出部分读按天归档 →
 * 聚合成条目 → 按前台时长倒序 → 最多 30 个」连读，现在两段查询与结果整理各成一个方法。
 *
 * <p>应用用时统计是手机使用页的唯一数据来源：15 分钟桶只覆盖近 7 天（`now - 7 天` 与 fromTs 取大），
 * 更早的部分必须落到 `phone_days` 按天表；两段都用同一个 `%过滤%`；结果按前台时长降序、只留前 30。
 */
public class PhoneStoreAppTotalsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/PhoneStore.java";

    private static final String SIG = "    List<AppDatabase.PhoneAppTotal> phoneAppTotals(long fromTs, long toTs, String appFilter) {";

    private static final String SIG_BUCKETS = "    private void aggregateBuckets(java.util.LinkedHashMap<String, long[]> agg,";

    private static final String SIG_DAYS = "    private void aggregateDays(java.util.LinkedHashMap<String, long[]> agg,";

    private static final String SIG_TOTALS = "    private static List<AppDatabase.PhoneAppTotal> toTotals(java.util.LinkedHashMap<String, long[]> agg) {";

    private static final String[] MAIN = {
            "java.util.LinkedHashMap<String, long[]> agg = new java.util.LinkedHashMap<>();",
            "String filter = (appFilter == null || appFilter.trim().isEmpty()) ? null : \"%\" + appFilter.trim() + \"%\";",
            "long bucketFrom = Math.max(fromTs, System.currentTimeMillis() - 7L * 24L * 3600L * 1000L);",
            "try {",
            "aggregateBuckets(agg, bucketFrom, toTs, filter);",
            "if (fromTs < bucketFrom) {",
            "aggregateDays(agg, fromTs, bucketFrom, filter);",
            "}",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_DB\", PhoneStoreText.appTotalsFailed(e.getMessage()));",
            "}",
            "return toTotals(agg);",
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
    public void mainOnlyDrivesTheTwoQueries() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("phoneAppTotals must stay small (was 57 lines): " + b.size(), b.size() <= 20);
        assertEquals("app totals statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerRunsSqlOrAggregates() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not run raw queries", all.contains("rawQuery"));
        assertFalse("main must not call addTotal", all.contains("addTotal("));
        assertFalse("main must not sort totals", all.contains("Long.compare("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BUCKETS, SIG_DAYS, SIG_TOTALS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void bucketsKeepWindowAndFilter() {
        String b = bodyText(SIG_BUCKETS);
        assertTrue(b.contains("\"bucket_ts>=? AND bucket_ts<?\""));
        assertTrue(b.contains("if (filter != null) { where += \" AND app LIKE ?\"; args.add(filter); }"));
        assertTrue(b.contains("\" FROM phone_buckets WHERE \" + where + \" GROUP BY app\""));
        assertTrue(b.contains("addTotal(agg, c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getInt(4));"));
    }

    @Test
    public void daysKeepDateFormatAndTable() {
        String b = bodyText(SIG_DAYS);
        assertTrue(b.contains("new java.text.SimpleDateFormat(\"yyyy-MM-dd\", java.util.Locale.US)"));
        assertTrue(b.contains("\"day>=? AND day<?\""));
        assertTrue(b.contains("\" FROM phone_days WHERE \" + w2 + \" GROUP BY app\""));
        assertTrue(b.contains("addTotal(agg, c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getInt(4));"));
    }

    @Test
    public void totalsKeepSortAndCap() {
        String b = bodyText(SIG_TOTALS);
        assertTrue(b.contains("t.app = e.getKey();"));
        assertTrue(b.contains("return Long.compare(b.fgMs, a.fgMs);"));
        assertTrue(b.contains("if (out.size() > 30) return new ArrayList<>(out.subList(0, 30));"));
        assertTrue(b.contains("return out;"));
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