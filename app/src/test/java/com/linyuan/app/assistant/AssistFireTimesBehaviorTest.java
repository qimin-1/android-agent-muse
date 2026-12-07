package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * 定时激活的“下一次什么时候响”与助手自排准入规则。
 *
 * <p>全部是纯计算（不碰 Android API），用固定日历做输入：自排节流、最小提前量、
 * 最远 15 天、与既有时间点至少隔 5 分钟，以及用户周期时间与一次性时间取最近。
 */
public class AssistFireTimesBehaviorTest {

    private static final long MIN = 60_000L;

    @Test
    public void selfAddRejectsWithinCreateThrottle() {
        long now = at(2026, 10, 28, 8, 0);
        String why = AssistFireTimes.checkSelfAdd(now, now + 10 * MIN,
                null, now - 2 * MIN);
        assertNotNull(why);
        assertTrue(why.contains("5 minutes"));
        assertTrue(why.contains("minute(s) before"));
    }

    @Test
    public void createThrottleLiftsAtExactBoundary() {
        long now = at(2026, 10, 28, 8, 0);
        assertNull(AssistFireTimes.checkSelfAdd(now, now + 10 * MIN,
                null, now - 5 * MIN));
    }

    @Test
    public void selfAddRejectsTooSoonAndAllowsExactLead() {
        long now = at(2026, 10, 28, 8, 0);
        String why = AssistFireTimes.checkSelfAdd(now, now + 4 * MIN, null, 0L);
        assertNotNull(why);
        assertTrue(why.contains("at least 5 minutes"));

        assertNull("恰好 5 分钟后应允许",
                AssistFireTimes.checkSelfAdd(now, now + 5 * MIN, null, 0L));
    }

    @Test
    public void selfAddRejectsBeyondFifteenDays() {
        long now = at(2026, 10, 28, 8, 0);
        String why = AssistFireTimes.checkSelfAdd(now, now + 16L * 24 * 60 * MIN, null, 0L);
        assertNotNull(why);
        assertTrue(why.contains("15 days"));

        assertNull(AssistFireTimes.checkSelfAdd(now, now + 15L * 24 * 60 * MIN, null, 0L));
    }

    @Test
    public void selfAddRejectsTooCloseToExistingEvenWhenEarlier() {
        long now = at(2026, 10, 28, 8, 0);
        String why = AssistFireTimes.checkSelfAdd(now, now + 60 * MIN,
                Collections.singletonList(now + 58 * MIN), 0L);
        assertNotNull(why);
        assertTrue(why.contains("at least 5 minutes apart"));
    }

    @Test
    public void selfAddAllowsWhenEnoughGapAndSkipsNulls() {
        long now = at(2026, 10, 28, 8, 0);
        List<Long> existing = Arrays.asList(null, now + 70 * MIN);
        assertNull(AssistFireTimes.checkSelfAdd(now, now + 60 * MIN, existing, 0L));
    }

    @Test
    public void pendingCreateAtIgnoresPastAndMissingCreatedTimes() {
        long now = at(2026, 10, 28, 8, 0);
        List<Long> ats = Arrays.asList(now + 60 * MIN, now + 120 * MIN, now - 60 * MIN);
        List<Long> created = Arrays.asList(1000L, 2000L, 3000L);
        assertEquals(2000L, AssistFireTimes.pendingCreateAt(ats, created, now));

        assertEquals(0L, AssistFireTimes.pendingCreateAt(null, created, now));
        assertEquals(0L, AssistFireTimes.pendingCreateAt(ats, null, now));
        assertEquals(0L, AssistFireTimes.pendingCreateAt(
                Collections.singletonList(now + 60 * MIN),
                Collections.singletonList(0L), now));
    }

    @Test
    public void isoDayOfWeekMapsSundayToSeven() {
        Calendar c = Calendar.getInstance();
        c.set(2026, 10, 29, 12, 0, 0);
        assertEquals("2026-11-29 是周日", 7, AssistFireTimes.isoDow(c));
        c.set(2026, 10, 30, 12, 0, 0);
        assertEquals(1, AssistFireTimes.isoDow(c));
    }

    @Test
    public void dayMatchesHandlesEmptyAndList() {
        Calendar c = Calendar.getInstance();
        c.set(2026, 10, 30, 12, 0, 0);
        assertTrue(AssistFireTimes.dayMatches(c, null));
        assertTrue(AssistFireTimes.dayMatches(c, " "));
        assertTrue(AssistFireTimes.dayMatches(c, "1,3,5"));
        assertFalse(AssistFireTimes.dayMatches(c, "2,4"));
        assertTrue("坏 token 要跳过而不是抛异常", AssistFireTimes.dayMatches(c, "x,1"));
    }

    @Test
    public void atOnDayClampsAndFallsBackToMidnight() {
        Calendar day = Calendar.getInstance();
        day.set(2026, 10, 28, 15, 30, 0);

        long clamped = AssistFireTimes.atOnDay(day, "25:99");
        Calendar expect = (Calendar) day.clone();
        expect.set(Calendar.HOUR_OF_DAY, 23);
        expect.set(Calendar.MINUTE, 59);
        expect.set(Calendar.SECOND, 0);
        expect.set(Calendar.MILLISECOND, 0);
        assertEquals(expect.getTimeInMillis(), clamped);

        long fallback = AssistFireTimes.atOnDay(day, "not-a-time");
        expect.set(Calendar.HOUR_OF_DAY, 0);
        expect.set(Calendar.MINUTE, 0);
        assertEquals(expect.getTimeInMillis(), fallback);
    }

    @Test
    public void nextReturnsZeroWhenSwitchOff() {
        long now = at(2026, 10, 28, 8, 0);
        assertEquals(0L, AssistFireTimes.next(now, false,
                Collections.singletonList("09:00"), "", Collections.singletonList(now + MIN)));
    }

    @Test
    public void nextPicksUserTimeTodayOrTomorrow() {
        Calendar day = Calendar.getInstance();
        day.set(2026, 10, 28, 8, 0, 0);
        day.set(Calendar.MILLISECOND, 0);
        long now = day.getTimeInMillis();

        long today = AssistFireTimes.next(now, true,
                Collections.singletonList("09:00"), "", null);
        assertEquals(AssistFireTimes.atOnDay(day, "09:00"), today);

        Calendar tomorrow = (Calendar) day.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        long next = AssistFireTimes.next(now, true,
                Collections.singletonList("07:00"), "", null);
        assertEquals(AssistFireTimes.atOnDay(tomorrow, "07:00"), next);
    }

    @Test
    public void nextHonoursWeeklyDays() {
        Calendar day = Calendar.getInstance();
        day.set(2026, 10, 28, 8, 0, 0);
        day.set(Calendar.MILLISECOND, 0);
        long now = day.getTimeInMillis();

        Calendar tomorrow = (Calendar) day.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        String onlyTomorrow = String.valueOf(AssistFireTimes.isoDow(tomorrow));

        long next = AssistFireTimes.next(now, true,
                Collections.singletonList("07:00"), onlyTomorrow, null);
        assertEquals(AssistFireTimes.atOnDay(tomorrow, "07:00"), next);
    }

    @Test
    public void nextTakesEarlierOfUserTimeAndSelfSchedule() {
        Calendar day = Calendar.getInstance();
        day.set(2026, 10, 28, 8, 0, 0);
        day.set(Calendar.MILLISECOND, 0);
        long now = day.getTimeInMillis();

        long selfEarlier = now + 10 * MIN;
        long next = AssistFireTimes.next(now, true,
                Collections.singletonList("23:59"), "", Collections.singletonList(selfEarlier));
        assertEquals(selfEarlier, next);

        long selfPast = now - 10 * MIN;
        long userTime = AssistFireTimes.next(now, true,
                Collections.singletonList("09:00"), "", Collections.singletonList(selfPast));
        assertEquals(AssistFireTimes.atOnDay(day, "09:00"), userTime);

        assertEquals("只有过去的自排 + 没有周期时间 → 0", 0L,
                AssistFireTimes.next(now, true, null, "", Collections.singletonList(selfPast)));
    }

    private static long at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(year, month, day, hour, minute, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}