package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DurationTextTest {

    @Test
    public void clockPadsSecondsAndNeverCapsMinutes() {
        assertEquals("0:00", DurationText.clock(-1));
        assertEquals("0:00", DurationText.clock(0));
        assertEquals("0:00", DurationText.clock(999));
        assertEquals("0:01", DurationText.clock(1000));
        assertEquals("0:59", DurationText.clock(59999));
        assertEquals("1:00", DurationText.clock(60000));
        assertEquals("59:59", DurationText.clock(3599000));
        assertEquals("60:00", DurationText.clock(3600000));
        assertEquals("100:05", DurationText.clock(6005000));
    }

    @Test
    public void chipUsesSecondsUnderAMinute() {
        assertEquals("0s", DurationText.chip(0));
        assertEquals("0s", DurationText.chip(999));
        assertEquals("1s", DurationText.chip(1000));
        assertEquals("59s", DurationText.chip(59999));
    }

    @Test
    public void chipDropsZeroRemainder() {
        assertEquals("1分", DurationText.chip(60000));
        assertEquals("1分1秒", DurationText.chip(61000));
        assertEquals("59分59秒", DurationText.chip(3599000));
        assertEquals("1小时", DurationText.chip(3600000));
        assertEquals("1小时1分", DurationText.chip(3660000));
        assertEquals("2小时30分", DurationText.chip(9000000));
    }

    @Test
    public void chipIgnoresSubSecondRemainder() {
        assertEquals("1分5秒", DurationText.chip(65999));
    }

    @Test
    public void cooldownCoversAllBands() {
        assertEquals("0秒", DurationText.cooldown(0));
        assertEquals("0秒", DurationText.cooldown(-5));
        assertEquals("45秒", DurationText.cooldown(45));
        assertEquals("2分", DurationText.cooldown(120));
        assertEquals("2分30秒", DurationText.cooldown(150));
        assertEquals("1小时", DurationText.cooldown(3600));
        assertEquals("1小时5分", DurationText.cooldown(3900));
    }
}
