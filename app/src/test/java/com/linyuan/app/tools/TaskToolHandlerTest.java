package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TaskToolHandlerTest {

    @Test
    public void onceAtUsesDelayWhenPositive() {
        assertEquals(1_000L + 5 * 60_000L, TaskToolHandler.onceAt(1_000L, 5));
    }

    @Test
    public void onceAtDefaultsToOneMinute() {
        assertEquals(1_000L + 60_000L, TaskToolHandler.onceAt(1_000L, 0));
        assertEquals(1_000L + 60_000L, TaskToolHandler.onceAt(1_000L, -3));
    }

    @Test
    public void describeWhenDailyAndWeekly() {
        assertEquals("每天 09:05", TaskToolHandler.describeWhen(1, 9, 5, 1, 0L));
        assertEquals("周三 18:30", TaskToolHandler.describeWhen(2, 18, 30, 3, 0L));
        assertEquals("周日 00:00", TaskToolHandler.describeWhen(2, 0, 0, 7, 0L));
    }

    @Test
    public void describeWhenOnceFormatsDate() {
        long ts = 0L;
        String s = TaskToolHandler.describeWhen(0, 0, 0, 1, ts);
        assertEquals(16, s.length());
    }

    @Test
    public void clampBounds() {
        assertEquals(0, TaskToolHandler.clamp(-5, 0, 23));
        assertEquals(23, TaskToolHandler.clamp(99, 0, 23));
        assertEquals(7, TaskToolHandler.clamp(7, 1, 7));
    }
}