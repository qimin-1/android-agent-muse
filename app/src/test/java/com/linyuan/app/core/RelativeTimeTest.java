package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;

public class RelativeTimeTest {

    private static long at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void sameDayShowsOnlyTime() {
        long now = at(2026, 10, 22, 14, 30);
        assertEquals("09:05", RelativeTime.format(at(2026, 10, 22, 9, 5), now));
        assertEquals("23:59", RelativeTime.format(at(2026, 10, 22, 23, 59), now));
    }

    @Test
    public void yesterdayIsPrefixed() {
        long now = at(2026, 10, 22, 14, 30);
        assertEquals("昨天 23:59", RelativeTime.format(at(2026, 10, 21, 23, 59), now));
        assertEquals("昨天 00:00", RelativeTime.format(at(2026, 10, 21, 0, 0), now));
    }

    @Test
    public void yesterdayWorksAcrossMonthBoundary() {
        long now = at(2026, 11, 1, 8, 0);
        assertEquals("昨天 22:10", RelativeTime.format(at(2026, 10, 31, 22, 10), now));
    }

    @Test
    public void yesterdayWorksAcrossYearBoundary() {
        long now = at(2027, 1, 1, 8, 0);
        assertEquals("昨天 22:10", RelativeTime.format(at(2026, 12, 31, 22, 10), now));
    }

    @Test
    public void sameYearShowsMonthAndDay() {
        long now = at(2026, 10, 22, 14, 30);
        assertEquals("10-20 08:07", RelativeTime.format(at(2026, 10, 20, 8, 7), now));
        assertEquals("01-01 00:00", RelativeTime.format(at(2026, 1, 1, 0, 0), now));
    }

    @Test
    public void otherYearsShowFullDate() {
        long now = at(2026, 10, 22, 14, 30);
        assertEquals("2025-12-31 23:59", RelativeTime.format(at(2025, 12, 31, 23, 59), now));
        assertEquals("2024-02-29 06:00", RelativeTime.format(at(2024, 2, 29, 6, 0), now));
    }

    @Test
    public void futureTimestampFallsBackToSameYearStyle() {
        long now = at(2026, 10, 22, 14, 30);
        assertEquals("10-23 09:00", RelativeTime.format(at(2026, 10, 23, 9, 0), now));
    }

    @Test
    public void clockAlwaysShowsHourAndMinute() {
        assertEquals("09:05", RelativeTime.clock(at(2026, 10, 22, 9, 5)));
        assertEquals("00:00", RelativeTime.clock(at(2025, 1, 1, 0, 0)));
        assertEquals("23:59", RelativeTime.clock(at(2024, 2, 29, 23, 59)));
    }
}
