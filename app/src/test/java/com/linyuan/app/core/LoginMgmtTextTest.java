package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r426：登录账号管理行两态文案的行为用例。 */
public class LoginMgmtTextTest {

    @Test
    public void zeroShowsEmptyState() {
        assertEquals("🔑 已记住的登录账号：还没有", LoginMgmtText.row(0));
    }

    @Test
    public void oneShowsCount() {
        assertEquals("🔑 已记住的登录账号（1）", LoginMgmtText.row(1));
    }

    @Test
    public void manyShowCount() {
        assertEquals("🔑 已记住的登录账号（12）", LoginMgmtText.row(12));
    }

    @Test
    public void negativeKeepsCountAsIs() {
        assertEquals("🔑 已记住的登录账号（-1）", LoginMgmtText.row(-1));
    }

    @Test
    public void maxValueKeepsCountAsIs() {
        assertEquals("🔑 已记住的登录账号（2147483647）", LoginMgmtText.row(Integer.MAX_VALUE));
    }
}