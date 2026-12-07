package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.AutoReplyRule;
import com.linyuan.app.groupchat.AutoReplyRuleText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * V3-053：根包服务的可 JVM 路径——自动回复规则的持久化/时间窗/星期匹配，
 * 以及定时任务的下一触发时刻。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RootServicesRobolectricTest {

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static AutoReplyRule rule(String name, int start, int end) {
        AutoReplyRule r = new AutoReplyRule();
        r.name = name;
        r.startMinute = start;
        r.endMinute = end;
        return r;
    }

    @Test
    public void autoReplyRulePersistsUpsertAndDelete() {
        Context c = ctx();
        AutoReplyRule.saveAll(c, new ArrayList<>());
        assertEquals(0, AutoReplyRule.list(c, false).size());

        AutoReplyRule r = rule("工作时段", 540, 1080);
        r.model = "m1";
        r.baseUrl = "http://x";
        r.apiKey = "k";
        r.thinkLevel = 2;
        AutoReplyRule.upsert(c, r);
        long id = r.id;
        assertTrue("应自动分配 id", id > 0);

        List<AutoReplyRule> all = AutoReplyRule.list(c, false);
        assertEquals(1, all.size());
        assertEquals("工作时段", all.get(0).name);
        assertEquals("m1", all.get(0).model);
        assertEquals("http://x", all.get(0).baseUrl);
        assertEquals(2, all.get(0).thinkLevel);
        assertEquals(540, all.get(0).startMinute);

        r.name = "改名后的工作时段";
        r.enabled = false;
        AutoReplyRule.upsert(c, r);
        assertEquals(1, AutoReplyRule.list(c, false).size());
        assertEquals("改名后的工作时段", AutoReplyRule.list(c, false).get(0).name);
        assertEquals("停用规则不该出现在只启用的查询里", 0, AutoReplyRule.list(c, true).size());

        AutoReplyRule.delete(c, id);
        assertEquals(0, AutoReplyRule.list(c, false).size());
    }

    @Test
    public void autoReplyRuleTimeWindowHandlesCrossMidnight() {
        AutoReplyRule night = rule("夜间", 1380, 180);
        assertTrue("23:00 在夜间窗内", night.containsMinute(23 * 60));
        assertTrue("00:30 在夜间窗内", night.containsMinute(30));
        assertTrue("03:00 边界内", night.containsMinute(180));
        assertFalse("12:00 不在夜间窗内", night.containsMinute(12 * 60));

        AutoReplyRule day = rule("白天", 540, 1080);
        assertTrue(day.containsMinute(600));
        assertFalse(day.containsMinute(60));
        assertFalse("结束边界外一分钟", day.containsMinute(1081));
        assertTrue("结束边界包含", day.containsMinute(1080));

        AutoReplyRule allDay = rule("全天", 0, 0);
        assertTrue(allDay.containsMinute(0));
        assertTrue(allDay.containsMinute(12 * 60));
        assertTrue(allDay.containsMinute(23 * 60));
    }

    @Test
    public void autoReplyRuleDayMaskMatchesCalendarDays() {
        AutoReplyRule r = rule("工作日", 540, 1080);
        r.dayMask = 0x1F; // 周一到周五
        assertTrue(r.matchesDay(Calendar.MONDAY));
        assertTrue(r.matchesDay(Calendar.FRIDAY));
        assertFalse(r.matchesDay(Calendar.SATURDAY));
        assertFalse(r.matchesDay(Calendar.SUNDAY));

        r.dayMask = 0x60; // 周末
        assertFalse(r.matchesDay(Calendar.MONDAY));
        assertTrue(r.matchesDay(Calendar.SATURDAY));
        assertTrue(r.matchesDay(Calendar.SUNDAY));

        assertFalse("非法 day 值直接不匹配", r.matchesDay(99));
    }

    @Test
    public void autoReplyRuleDescribeCoversFourDayShapes() {
        AutoReplyRule daily = rule("", 540, 1080);
        daily.dayMask = 0x7F;
        String dailyText = daily.describe();
        assertTrue("每日应带「每天」", dailyText.contains(AutoReplyRuleText.daily()));
        assertTrue("应带起止时间", dailyText.contains("09:00") && dailyText.contains("18:00"));

        AutoReplyRule work = rule("", 540, 1080);
        work.dayMask = 0x1F;
        assertTrue(work.describe().contains(AutoReplyRuleText.workdays()));

        AutoReplyRule weekend = rule("", 540, 1080);
        weekend.dayMask = 0x60;
        assertTrue(weekend.describe().contains(AutoReplyRuleText.weekend()));

        AutoReplyRule custom = rule("", 1380, 180);
        custom.dayMask = 0x03; // 周一、周二
        String text = custom.describe();
        assertTrue(text.contains(AutoReplyRuleText.dayPrefix() + AutoReplyRule.DAY_NAMES[0]));
        assertTrue(text.contains(AutoReplyRuleText.dayPrefix() + AutoReplyRule.DAY_NAMES[1]));
        assertTrue("跨午夜应带「次日」后缀", text.contains(AutoReplyRuleText.nextDaySuffix()));

        AutoReplyRule none = rule("", 540, 1080);
        none.dayMask = 0;
        assertTrue(none.describe().contains(AutoReplyRuleText.noWeekday()));
    }

    @Test
    public void autoReplyRuleFmtMinuteWrapsDayBoundary() {
        assertEquals("00:00", AutoReplyRule.fmtMinute(0));
        assertEquals("09:05", AutoReplyRule.fmtMinute(9 * 60 + 5));
        assertEquals("23:59", AutoReplyRule.fmtMinute(23 * 60 + 59));
        assertEquals("00:00", AutoReplyRule.fmtMinute(24 * 60));
    }

    // ---------- 定时任务 ----------

    private static AppDatabase.ScheduledTask task(int type, long timeMillis, int dow) {
        AppDatabase.ScheduledTask t = new AppDatabase.ScheduledTask();
        t.scheduleType = type;
        t.timeMillis = timeMillis;
        t.dayOfWeek = dow;
        return t;
    }

    @Test
    public void onceTaskTriggersOnlyInTheFuture() {
        long now = System.currentTimeMillis();
        long future = TaskScheduler.nextTriggerAt(task(0, now + 60_000L, 0));
        assertEquals(now + 60_000L, future);
        assertEquals("过去的一次性任务不再触发", 0,
                TaskScheduler.nextTriggerAt(task(0, now - 60_000L, 0)));
    }

    @Test
    public void dailyTaskAlwaysLandsWithinNextDay() {
        long now = System.currentTimeMillis();
        long at = TaskScheduler.nextTriggerAt(task(1, 9 * 60, 0));
        assertTrue("应在未来", at > now);
        assertTrue("应不超过 25 小时", at - now <= 25L * 3600 * 1000);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        assertEquals(9, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, c.get(Calendar.MINUTE));
    }

    @Test
    public void weeklyTaskLandsOnRequestedDay() {
        long now = System.currentTimeMillis();
        long at = TaskScheduler.nextTriggerAt(task(2, 10 * 60 + 30, 2));
        assertTrue("应在未来", at > now);
        assertTrue("应不超过 8 天", at - now <= 8L * 24 * 3600 * 1000);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        assertEquals(10, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, c.get(Calendar.MINUTE));
        assertEquals("dayOfWeek=2 映射到 Calendar 的周二", Calendar.TUESDAY,
                c.get(Calendar.DAY_OF_WEEK));
    }
}