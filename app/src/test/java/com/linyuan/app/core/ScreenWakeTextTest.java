package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定唤醒屏幕的失败日志。 */
public class ScreenWakeTextTest {

    @Test
    public void screenOnFailureCarriesCause() {
        assertEquals("点亮屏幕失败: boom", ScreenWakeText.screenOnFailed("boom"));
    }
}