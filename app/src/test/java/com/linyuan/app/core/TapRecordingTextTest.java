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

    @Test
    public void overlayLabelsAreExact() {
        assertEquals("任意界面", TapRecordingText.anyScreenLabel());
        assertEquals("本应用", TapRecordingText.thisAppLabel());
    }

    @Test
    public void pointLabelIsOneBased() {
        assertEquals("点位 1", TapRecordingText.pointLabel(0));
        assertEquals("点位 5", TapRecordingText.pointLabel(4));
    }

    @Test
    public void pointLabelForAppPrefixesAppName() {
        assertEquals("微信 点位 3", TapRecordingText.pointLabelForApp("微信", 2));
    }

    @Test
    public void clearConfirmReasonIsExact() {
        assertEquals("用户按了「清空重录」并确认", TapRecordingText.clearConfirmReason());
    }

    @Test
    public void overlayHintAndButtons() {
        assertEquals("● 正在录制点击步骤（在任意界面都有效）", TapRecordingText.overlayHintHead());
        assertEquals("\n点一下 = 记一个点；按住点位拖动 = 挪到别处；按住点位别动、松手 = 删掉那一个。",
                TapRecordingText.overlayHintBody());
        assertEquals("\n底部：撤销上一步 / 清空重录 / 完成录制", TapRecordingText.overlayHintBar());
        assertEquals("撤销", TapRecordingText.undoButton());
        assertEquals("清空重录", TapRecordingText.clearButton());
        assertEquals("完成录制", TapRecordingText.finishButton());
        assertEquals("松手删除", TapRecordingText.releaseToDelete());
        assertEquals("没有悬浮窗权限，无法开系统级录制层", TapRecordingText.overlayPermissionMissing());
        assertEquals("addView 失败: boom", TapRecordingText.addViewFailed() + "boom");
    }
}
