package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 通知与系统岛诊断文案的行为测试。 */
public class IslandLogTextTest {

    @Test
    public void notifyFailedKeepsMessage() {
        assertEquals("单聊提醒失败: boom", IslandLogText.notifyFailed("boom"));
    }

    @Test
    public void notifyFailedKeepsNullAsText() {
        assertEquals("单聊提醒失败: null", IslandLogText.notifyFailed(null));
    }

    @Test
    public void islandUnavailableFallbackKeepsError() {
        assertEquals("系统岛不可用，回退应用内岛: java.lang.IllegalStateException: boom",
                IslandLogText.islandUnavailableFallback(new IllegalStateException("boom")));
    }

    @Test
    public void backgroundPinFailedKeepsError() {
        assertEquals("退后台开桌面常驻失败: java.lang.IllegalStateException: boom",
                IslandLogText.backgroundPinFailed(new IllegalStateException("boom")));
    }

    @Test
    public void callToggleFailedKeepsError() {
        assertEquals("通话岛开关失败: java.lang.IllegalStateException: boom",
                IslandLogText.callToggleFailed(new IllegalStateException("boom")));
    }

    @Test
    public void foregroundUnpinFailedKeepsError() {
        assertEquals("回前台关桌面常驻失败: java.lang.IllegalStateException: boom",
                IslandLogText.foregroundUnpinFailed(new IllegalStateException("boom")));
    }
}