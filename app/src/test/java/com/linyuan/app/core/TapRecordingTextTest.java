package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 点击录制文案的行为测试。 */
public class TapRecordingTextTest {

    @Test
    public void clearTitleIsExact() {
        assertEquals("清空重录？", TapRecordingText.clearTitle());
    }

    @Test
    public void clearBodyCountsPoints() {
        assertEquals("会删掉这次已录的全部 3 个点位，然后从第 1 个重新开始。\n\n"
                + "删掉后无法恢复；只想退掉最后几个点位的话，用「撤销」。",
                TapRecordingText.clearBody(3));
    }

    @Test
    public void clearBodyHandlesZero() {
        assertEquals("会删掉这次已录的全部 0 个点位，然后从第 1 个重新开始。\n\n"
                + "删掉后无法恢复；只想退掉最后几个点位的话，用「撤销」。",
                TapRecordingText.clearBody(0));
    }

    @Test
    public void clearButtonIsExact() {
        assertEquals("清空重录", TapRecordingText.clearButton());
    }

    @Test
    public void alreadyStoppedIsExact() {
        assertEquals("录制已结束", TapRecordingText.alreadyStopped());
    }

    @Test
    public void notRecordingIsExact() {
        assertEquals("还没有在录制", TapRecordingText.notRecording());
    }

    @Test
    public void stoppedToastCountsPoints() {
        assertEquals("录制结束：记了 5 个点", TapRecordingText.stoppedToast(5));
    }

    @Test
    public void stoppedToastHandlesZero() {
        assertEquals("录制结束：记了 0 个点", TapRecordingText.stoppedToast(0));
    }

    @Test
    public void overlayOpenFailedKeepsDetail() {
        assertEquals("录制层打开失败：denied", TapRecordingText.overlayOpenFailed("denied"));
    }

    @Test
    public void overlayOpenFailedKeepsNullAsText() {
        assertEquals("录制层打开失败：null", TapRecordingText.overlayOpenFailed(null));
    }

    @Test
    public void overlayNotReadyIsExact() {
        assertEquals("录制层打开失败（界面还没准备好）", TapRecordingText.overlayNotReady());
    }

    @Test
    public void overlayNotAttachedIsExact() {
        assertEquals("没能挂上录制层", TapRecordingText.overlayNotAttached());
    }
}