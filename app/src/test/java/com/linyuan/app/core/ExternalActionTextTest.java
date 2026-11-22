package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 外部动作失败提示的行为测试。 */
public class ExternalActionTextTest {

    @Test
    public void appOpenFailedKeepsMessage() {
        assertEquals("打开应用失败：boom", ExternalActionText.appOpenFailed("boom"));
    }

    @Test
    public void appOpenFailedKeepsNullAsText() {
        assertEquals("打开应用失败：null", ExternalActionText.appOpenFailed(null));
    }

    @Test
    public void dialPermissionMissingIsExact() {
        assertEquals("未授予直接拨号权限，已打开拨号盘，请手动按拨打",
                ExternalActionText.dialPermissionMissing());
    }

    @Test
    public void dialFailedKeepsMessage() {
        assertEquals("拨号失败：denied", ExternalActionText.dialFailed("denied"));
    }

    @Test
    public void dialFailedKeepsNullAsText() {
        assertEquals("拨号失败：null", ExternalActionText.dialFailed(null));
    }

    @Test
    public void webUrlMissingIsExact() {
        assertEquals("这个网页没有地址", ExternalActionText.webUrlMissing());
    }

    @Test
    public void webOpenFailedKeepsMessage() {
        assertEquals("打不开这个网页：timeout", ExternalActionText.webOpenFailed("timeout"));
    }
}