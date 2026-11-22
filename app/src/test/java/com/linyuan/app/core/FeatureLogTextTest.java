package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 外部能力诊断文案的行为测试。 */
public class FeatureLogTextTest {

    @Test
    public void taskStartFailedKeepsMessage() {
        assertEquals("拉起主助手失败: boom", FeatureLogText.taskStartFailed("boom"));
    }

    @Test
    public void taskStartFailedKeepsNullAsText() {
        assertEquals("拉起主助手失败: null", FeatureLogText.taskStartFailed(null));
    }

    @Test
    public void taskStartedAfterFormatsMillis() {
        assertEquals("主助手已拉起（等了 1500ms）", FeatureLogText.taskStartedAfter(1500));
    }

    @Test
    public void operationTimeoutFormatsWhatAndMillis() {
        assertEquals("加载设置 超时 8000ms", FeatureLogText.operationTimeout("加载设置", 8000L));
    }

    @Test
    public void webOpenFailedKeepsError() {
        assertEquals("打开网页失败: java.lang.IllegalStateException: boom",
                FeatureLogText.webOpenFailed(new IllegalStateException("boom")));
    }

    @Test
    public void webOpenFailedKeepsNullAsText() {
        assertEquals("打开网页失败: null", FeatureLogText.webOpenFailed(null));
    }

    @Test
    public void amapInitFailedKeepsError() {
        assertEquals("高德初始化失败: java.lang.IllegalStateException: boom",
                FeatureLogText.amapInitFailed(new IllegalStateException("boom")));
    }
}