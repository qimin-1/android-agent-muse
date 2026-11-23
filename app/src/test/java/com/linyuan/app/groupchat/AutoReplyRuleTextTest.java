package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r580：锁定时段规则的星期名、整周说法与两个后缀。 */
public class AutoReplyRuleTextTest {

    @Test
    public void dayNames() {
        assertEquals(7, AutoReplyRuleText.dayNames().length);
        assertEquals("一", AutoReplyRuleText.dayNames()[0]);
        assertEquals("日", AutoReplyRuleText.dayNames()[6]);
    }

    @Test
    public void wholeWeek() {
        assertEquals("每天", AutoReplyRuleText.daily());
        assertEquals("工作日", AutoReplyRuleText.workdays());
        assertEquals("周末", AutoReplyRuleText.weekend());
        assertEquals("周", AutoReplyRuleText.dayPrefix());
    }

    @Test
    public void suffixes() {
        assertEquals("（未选星期）", AutoReplyRuleText.noWeekday());
        assertEquals("（次日）", AutoReplyRuleText.nextDaySuffix());
    }

    @Test
    public void failureLogs() {
        assertEquals("读时段规则失败: bad json", AutoReplyRuleText.readFailedLog("bad json"));
        assertEquals("写时段规则失败: io", AutoReplyRuleText.writeFailedLog("io"));
    }
}