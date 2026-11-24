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
 * 锁住第 233 轮对 PhoneAwareness.historyText 的拆分：原来 75 行里连做「时长与起点 → 标题 → calls /
 * notifications / timeline / app 用量四条分支」各自成段，现在主方法只算窗口与表头，四段各一个方法。
 *
 * <p>手机记录是模型「看手机」的入口：calls 要权限不足时明说、notifications 要开关关掉时明说、
 * timeline 的聚合粒度随窗口变（≤6h 用 BUCKET_MS、≤48h 半小时、≤20d 小时、更长按天）、app 用量要
 * 区分打开次数/点击/滑动。任何文案或阈值走动都会让模型误判用户状态。
 */
public class PhoneAwarenessHistoryTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/PhoneAwareness.java";

    private static final String SIG = "    public static String historyText(Context c, AppDatabase d, double hours, String appFilter, String mode) {";

    private static final String SIG_CALLS = "    private static String historyCalls(Context c, AppDatabase d, StringBuilder sb, long from) {";

    private static final String SIG_NOTIFS = "    private static String historyNotifications(Context c, AppDatabase d, StringBuilder sb, long from) {";

    private static final String SIG_TIMELINE = "    private static String historyTimeline(AppDatabase d, StringBuilder sb, long from, long now,";

    private static final String SIG_TOTALS = "    private static String historyAppTotals(AppDatabase d, StringBuilder sb, long from, long now, String appFilter) {";

    private static final String[] MAIN = {
            "if (c == null || d == null) return \"Phone awareness is unavailable.\";",
            "if (!enabled(c)) return \"Phone awareness is currently turned off.\";",
            "try {",
            "flushNow(c);",
            "long now = System.currentTimeMillis();",
            "double h = hours <= 0 ? 24 : Math.min(hours, 24 * 365);",
            "long from = now - (long) (h * 3600L * 1000L);",
            "String m = mode == null ? \"\" : mode.trim().toLowerCase(Locale.ROOT);",
            "StringBuilder sb = new StringBuilder();",
            "sb.append(\"Phone records (last \").append(PhoneText.windowText(h));",
            "if (appFilter != null && !appFilter.trim().isEmpty()) sb.append(\", only \").append(appFilter.trim());",
            "sb.append(\"):\\n\");",
            "if (\"calls\".equals(m)) return historyCalls(c, d, sb, from);",
            "if (\"notifications\".equals(m)) return historyNotifications(c, d, sb, from);",
            "if (\"timeline\".equals(m)) return historyTimeline(d, sb, from, now, h, appFilter);",
            "return historyAppTotals(d, sb, from, now, appFilter);",
            "} catch (Throwable t) {",
            "return \"Failed to read phone records: \" + t.getMessage();",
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
        fail("PhoneAwareness.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyComputesWindowAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("historyText must stay small (was 75 lines): " + b.size(), b.size() <= 24);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerQueriesEachMode() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not list calls", all.contains("listPhoneCalls("));
        assertFalse("main must not aggregate buckets", all.contains("aggregatePhoneBuckets("));
        assertFalse("main must not read app totals", all.contains("phoneAppTotals("));
    }

    @Test
    public void helpersFollowTheMainMethodInBranchOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CALLS, SIG_NOTIFS, SIG_TIMELINE, SIG_TOTALS}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void callsKeepPermissionAndDuration() {
        String b = bodyText(SIG_CALLS);
        assertTrue(b.contains("if (!callsOn(c) || !hasCallLogPermission(c)) return \"Call logging is off or lacks permission.\";"));
        assertTrue(b.contains("d.listPhoneCalls(from, 60);"));
        assertTrue(b.contains("(no calls in this window)"));
        assertTrue(b.contains("callTypeText(cl.type)).append(PhoneText.callWho(cl))"));
        assertTrue(b.contains("if (cl.dur > 0) sb.append(\" call \").append(cl.dur).append(\"s\");"));
    }

    @Test
    public void notificationsKeepOffSwitchAndFields() {
        String b = bodyText(SIG_NOTIFS);
        assertTrue(b.contains("if (!notifOn(c)) return \"Notification reading is currently off.\";"));
        assertTrue(b.contains("d.listPhoneNotifications(from, 200);"));
        assertTrue(b.contains("(no notifications in this window)"));
        assertTrue(b.contains("if (!TextUtils.isEmpty(n.title)) sb.append(\" · \").append(n.title);"));
        assertTrue(b.contains("if (!TextUtils.isEmpty(n.text)) sb.append(\": \").append(n.text);"));
    }

    @Test
    public void timelineKeepsFourGranularities() {
        String b = bodyText(SIG_TIMELINE);
        assertTrue(b.contains("long chunk = h <= 6 ? BUCKET_MS"));
        assertTrue(b.contains("(h <= 48 ? 30 * 60 * 1000L"));
        assertTrue(b.contains("(h <= 24 * 20 ? 3600L * 1000L : 24 * 3600L * 1000L));"));
        assertTrue(b.contains("d.aggregatePhoneBuckets(from, now, chunk, appFilter, 400);"));
        assertTrue(b.contains("chunk >= 3600000L"));
        assertTrue(b.contains("sb.append(\", \");"));
        assertTrue(b.contains("sb.append(PhoneText.cellText(cell));"));
        assertTrue(b.contains("sb.append(snapshotsLine(d, from, now));"));
    }

    @Test
    public void appTotalsKeepCounters() {
        String b = bodyText(SIG_TOTALS);
        assertTrue(b.contains("d.phoneAppTotals(from, now, appFilter);"));
        assertTrue(b.contains("(no records in this window)"));
        assertTrue(b.contains("\", opened \").append(t.switches).append(\" times\")"));
        assertTrue(b.contains("\", \").append(t.clicks).append(\" taps\")"));
        assertTrue(b.contains("\", \").append(t.scrolls).append(\" scrolls\")"));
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
        fail("PhoneAwareness.java not found");
    }
}