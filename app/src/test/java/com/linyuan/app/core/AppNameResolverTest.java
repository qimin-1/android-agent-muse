package com.linyuan.app.core;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class AppNameResolverTest {

    private static AppNameResolver.Host installed(String[]... entries) {
        List<String[]> list = new ArrayList<>(Arrays.asList(entries));
        return () -> list;
    }

    @Test
    public void commonAppsWinBeforeLookingAtInstalledList() {
        AppNameResolver.Result r = AppNameResolver.resolve(installed(), "微信");
        assertEquals("com.tencent.mm", r.pkg);
        assertNull(r.ambiguous);
    }

    @Test
    public void commonAppMatchIgnoresCaseAndSurroundingSpaces() {
        assertEquals("com.tencent.mobileqq", AppNameResolver.resolve(installed(), " QQ ").pkg);
    }

    @Test
    public void packageNameIsUsedAsIs() {
        assertEquals("com.example.custom", AppNameResolver.resolve(installed(), "com.example.custom").pkg);
    }

    @Test
    public void exactLabelBeatsPartialContains() {
        AppNameResolver.Result r = AppNameResolver.resolve(installed(
                new String[]{"拼多多商家版", "com.xunmeng.pinduoduo.seller"},
                new String[]{"拼多多", "com.xunmeng.pinduoduo"}), "拼多多");
        assertEquals("com.xunmeng.pinduoduo", r.pkg);
    }

    @Test
    public void singleContainsHitIsAccepted() {
        AppNameResolver.Result r = AppNameResolver.resolve(installed(
                new String[]{"网易云音乐", "com.netease.cloudmusic"}), "音乐");
        assertEquals("com.netease.cloudmusic", r.pkg);
    }

    @Test
    public void multipleContainsHitsAreReportedNotGuessed() {
        AppNameResolver.Result r = AppNameResolver.resolve(installed(
                new String[]{"拼多多", "com.xunmeng.pinduoduo"},
                new String[]{"拼多多商家版", "com.xunmeng.pinduoduo.seller"}), "拼多");
        assertNull(r.pkg);
        assertNotNull(r.ambiguous);
        assertEquals("「拼多多」(com.xunmeng.pinduoduo)、「拼多多商家版」(com.xunmeng.pinduoduo.seller)", r.ambiguous);
    }

    @Test
    public void noMatchReturnsNullBothFields() {
        AppNameResolver.Result r = AppNameResolver.resolve(installed(), "不存在的应用");
        assertNull(r.pkg);
        assertNull(r.ambiguous);
    }

    @Test
    public void nullOrBlankInputDoesNotThrow() {
        assertNull(AppNameResolver.resolve(installed(), null).pkg);
        AppNameResolver.Result r = AppNameResolver.resolve(installed(), "   ");
        assertNull(r.pkg);
        assertFalse(r.ambiguous != null);
    }
}
