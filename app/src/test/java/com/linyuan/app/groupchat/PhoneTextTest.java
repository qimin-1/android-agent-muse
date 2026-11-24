package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** PhoneText 的真行为测试：分桶/分组/时长文案的边界与排序。 */
public class PhoneTextTest {

    private static AppDatabase.PhoneBucketCell cell(long ts, String app, long fgMs, int clicks, int scrolls) {
        AppDatabase.PhoneBucketCell c = new AppDatabase.PhoneBucketCell();
        c.bucketTs = ts;
        c.app = app;
        c.fgMs = fgMs;
        c.clicks = clicks;
        c.scrolls = scrolls;
        c.switches = 1;
        return c;
    }

    @Test
    public void windowTextPicksTheLargestUnit() {
        assertEquals("1 minutes", PhoneText.windowText(0.001));
        assertEquals("30 minutes", PhoneText.windowText(0.5));
        assertEquals("2 hours", PhoneText.windowText(1.6));
        assertEquals("3 days", PhoneText.windowText(72));
    }

    @Test
    public void durationTextHandlesZeroSubMinuteMinutesAndHours() {
        assertEquals("0 min", PhoneText.durationText(0));
        assertEquals("0 min", PhoneText.durationText(-5));
        assertEquals("<1 min", PhoneText.durationText(30_000L));
        assertEquals("5 min", PhoneText.durationText(5 * 60_000L));
        assertEquals("1h 30m", PhoneText.durationText(90 * 60_000L));
    }

    @Test
    public void kindTextMapsKnownKindsAndFallsBackToRaw() {
        assertEquals("switched to", PhoneText.kindText("switch"));
        assertEquals("tapped", PhoneText.kindText("click"));
        assertEquals("scrolled", PhoneText.kindText("scroll"));
        assertEquals("", PhoneText.kindText("inapp"));
        assertEquals("mystery", PhoneText.kindText("mystery"));
        assertEquals("null", PhoneText.kindText(null));
    }

    @Test
    public void callWhoPrefersNameThenNumberTail() {
        AppDatabase.PhoneCall call = new AppDatabase.PhoneCall();
        call.name = "张三";
        call.number = "13800001111";
        assertEquals(" 张三", PhoneText.callWho(call));

        call.name = "";
        assertEquals(" number ending 1111", PhoneText.callWho(call));

        call.number = " 999 ";
        assertEquals(" 999", PhoneText.callWho(call));

        call.number = "";
        assertEquals(" unknown number", PhoneText.callWho(call));
    }

    @Test
    public void capTokensLeavesSmallTextAloneAndTruncatesLongText() {
        assertEquals("hello", PhoneText.capTokens("hello", 100));
        String longText = repeat("字", 5000);
        String capped = PhoneText.capTokens(longText, 10);
        assertTrue(capped.length() < longText.length());
        assertTrue(capped.endsWith("…(awareness block too long, truncated)\n"));
    }

    @Test
    public void shortenCollapsesNewlinesAndHonorsLimit() {
        assertEquals("", PhoneText.shorten(null, 10));
        assertEquals("a b", PhoneText.shorten(" a\nb ", 10));
        assertEquals("abcdef…", PhoneText.shorten("abcdefgh", 6));
    }

    @Test
    public void bucketLineSortsEachBucketByForegroundTime() {
        long t = 1_700_000_000_000L;
        List<AppDatabase.PhoneBucketCell> cells = new ArrayList<>();
        cells.add(cell(t, "short", 60_000L, 0, 0));
        cells.add(cell(t, "long", 10 * 60_000L, 2, 1));
        String line = PhoneText.bucketLine(cells, 1);
        assertTrue(line.contains("long"));
        assertTrue(!line.contains("short"));
    }

    @Test
    public void groupLineAggregatesDayTotalsAndAppCaps() {
        long t = 1_700_000_000_000L;
        List<AppDatabase.PhoneBucketCell> cells = new ArrayList<>();
        cells.add(cell(t, "appA", 2 * 60_000L, 1, 0));
        cells.add(cell(t, "appB", 60_000L, 0, 2));
        cells.add(cell(t, "appC", 30_000L, 0, 0));
        cells.add(cell(t, "appD", 10_000L, 0, 0));
        String day = PhoneText.groupLine(cells, "day");
        assertTrue(day.contains("3 min"));
        assertTrue(day.contains("appA 2 min"));
        assertTrue(day.contains("etc., 4 apps"));

        String hour = PhoneText.groupLine(cells, "hour");
        assertTrue(hour.contains("appA"));
        assertTrue(hour.contains("taps"));
    }

    @Test
    public void cellTextAddsDurationAndCountersOnlyWhenPresent() {
        AppDatabase.PhoneBucketCell c = cell(0L, "app", 29_999L, 0, 0);
        assertEquals("app", PhoneText.cellText(c));

        c.fgMs = 30_000L;
        c.clicks = 2;
        c.scrolls = 3;
        assertEquals("app <1 min(2 taps/3 scrolls)", PhoneText.cellText(c));
    }

    @Test
    public void startOfTodayIsMidnightOfToday() {
        long start = PhoneText.startOfToday();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(start);
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, cal.get(Calendar.MINUTE));
        assertEquals(0, cal.get(Calendar.SECOND));
        assertEquals(0, cal.get(Calendar.MILLISECOND));
        assertTrue(start <= System.currentTimeMillis());
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(s);
        }
        return sb.toString();
    }
}