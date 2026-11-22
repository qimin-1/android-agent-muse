package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 平台辅助功能诊断文案的行为测试。 */
public class PlatformLogTextTest {

    @Test
    public void tapScriptMainThreadSkippedIsExact() {
        assertEquals("awaitTapDeleteConfirm 在主线程上被调用，跳过",
                PlatformLogText.tapScriptMainThreadSkipped());
    }

    @Test
    public void confirmDialogFailedKeepsError() {
        assertEquals("确认框弹不出来: java.lang.IllegalStateException: boom",
                PlatformLogText.confirmDialogFailed(new IllegalStateException("boom")));
    }

    @Test
    public void tapPointsClearedFormatsAllParts() {
        assertEquals("clear flow=delete 删了 3 个点 —— 用户确认",
                PlatformLogText.tapPointsCleared("delete", 3, "用户确认"));
    }

    @Test
    public void perceptionTreeOpenFailedKeepsError() {
        assertEquals("打开感知树失败: java.lang.IllegalStateException: boom",
                PlatformLogText.perceptionTreeOpenFailed(new IllegalStateException("boom")));
    }

    @Test
    public void mediaStoreWriteFailedKeepsMessage() {
        assertEquals("MediaStore 写入失败，试直接写: boom",
                PlatformLogText.mediaStoreWriteFailed("boom"));
    }

    @Test
    public void mediaStoreWriteFailedKeepsNullAsText() {
        assertEquals("MediaStore 写入失败，试直接写: null",
                PlatformLogText.mediaStoreWriteFailed(null));
    }

    @Test
    public void directWriteFailedKeepsMessage() {
        assertEquals("直接写入也失败: boom", PlatformLogText.directWriteFailed("boom"));
    }

    @Test
    public void settingsRestoreFailedKeepsError() {
        assertEquals("设置页还原失败: java.lang.IllegalStateException: boom",
                PlatformLogText.settingsRestoreFailed(new IllegalStateException("boom")));
    }

    @Test
    public void settingsTwoColumnFailedKeepsError() {
        assertEquals("设置页两列布局失败（保持原样）: java.lang.IllegalStateException: boom",
                PlatformLogText.settingsTwoColumnFailed(new IllegalStateException("boom")));
    }

    @Test
    public void topNoticeFailedKeepsMessage() {
        assertEquals("顶部公告失败: boom", PlatformLogText.topNoticeFailed("boom"));
    }

    @Test
    public void topNoticeFailedKeepsNullAsText() {
        assertEquals("顶部公告失败: null", PlatformLogText.topNoticeFailed(null));
    }
}