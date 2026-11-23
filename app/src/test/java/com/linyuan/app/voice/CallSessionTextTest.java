package com.linyuan.app.voice;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CallSessionTextTest {

    @Test
    public void permissionAndModeCopy() {
        assertEquals("需要麦克风权限才能通话，授权后再点一次通话", CallSessionText.micPermissionNeeded());
        assertEquals("📞通话中", CallSessionText.callModeActive());
        assertEquals("📞通话", CallSessionText.callModeIdle());
        assertEquals("通话已结束", CallSessionText.callEnded());
        assertEquals("📞 本次通话 1分20秒", CallSessionText.callSummary("1分20秒"));
    }

    @Test
    public void statusLineCopy() {
        assertEquals("实时通话中：直接说话，不用按任何键", CallSessionText.statusLive());
        assertEquals("正在听…", CallSessionText.listening());
        assertEquals("已打断，请继续说…", CallSessionText.interrupted());
        assertEquals("我正在回复，请等我说完再讲", CallSessionText.waitReply());
        assertEquals("识别中…", CallSessionText.recognizing());
        assertEquals("没听清，请再说一次", CallSessionText.notHeard());
    }

    @Test
    public void pauseAndTranscriptCopy() {
        assertEquals("文字已保留，可随时重播", CallSessionText.transcriptKept());
        assertEquals("已暂停，想好了点 ▶ 继续", CallSessionText.pausedHint());
        assertEquals("已暂停录音", CallSessionText.pausedTranscript());
        assertEquals("继续录音中…", CallSessionText.resumeHint());
    }

    @Test
    public void errorCopy() {
        assertEquals("未知错误", CallSessionText.unknownError());
        assertEquals("通话转写失败: timeout", CallSessionText.transcribeFailedLog("timeout"));
        assertEquals("语音转文字失败：timeout", CallSessionText.transcribeFailed("timeout"));
    }
}