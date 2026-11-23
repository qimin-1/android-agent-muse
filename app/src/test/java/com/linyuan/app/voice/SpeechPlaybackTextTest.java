package com.linyuan.app.voice;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SpeechPlaybackTextTest {

    @Test
    public void synthAndStreamLogs() {
        assertEquals("流式合成失败（跳过这句继续）: timeout",
                SpeechPlaybackText.streamSynthFailedLog("timeout"));
        assertEquals("合成线程异常: java.lang.IllegalStateException: boom",
                SpeechPlaybackText.synthThreadFailedLog(new IllegalStateException("boom")));
        assertEquals("▶ 开播[你好] 时长=1200ms", SpeechPlaybackText.streamStartLog("你好", 1200));
        assertEquals("✔ 播完[你好]", SpeechPlaybackText.streamDoneLog("你好"));
        assertEquals("播报出错 what=1 extra=-1004 文件=2048B",
                SpeechPlaybackText.streamErrorLog(1, -1004, 2048L));
        assertEquals("播放失败: bad file", SpeechPlaybackText.playFailedLog("bad file"));
    }

    @Test
    public void synthStatusAndToasts() {
        assertEquals("这条消息没有可朗读的文字", SpeechPlaybackText.noSpeakableText());
        assertEquals("正在播放", SpeechPlaybackText.statusPlaying());
        assertEquals("语音未配置（TTS），请先在设置里配置 TTS 或开启额度池",
                SpeechPlaybackText.ttsNotConfigured());
        assertEquals("正在合成语音…", SpeechPlaybackText.statusSynthesizing());
        assertEquals("已合成，正在播放", SpeechPlaybackText.statusSynthesized());
        assertEquals("语音合成失败：network", SpeechPlaybackText.synthFailed("network"));
    }

    @Test
    public void speakStatus() {
        assertEquals("正在播报", SpeechPlaybackText.statusSpeaking());
        assertEquals("播报完成", SpeechPlaybackText.statusSpeakDone());
        assertEquals("语音文件无法播放", SpeechPlaybackText.voiceFileUnplayable());
        assertEquals("语音播放失败：codec", SpeechPlaybackText.voicePlayFailed("codec"));
    }

    @Test
    public void replayStatusAndButton() {
        assertEquals("已暂停", SpeechPlaybackText.statusPaused());
        assertEquals("继续播放", SpeechPlaybackText.statusResume());
        assertEquals("正在回放", SpeechPlaybackText.statusReplaying());
        assertEquals("回放完成", SpeechPlaybackText.statusReplayDone());
        assertEquals("音频文件无法播放", SpeechPlaybackText.audioFileUnplayable());
        assertEquals("音频播放失败：codec", SpeechPlaybackText.audioPlayFailed("codec"));
        assertEquals("▶ 播放", SpeechPlaybackText.playButtonLabel());
        assertEquals("▶ 继续", SpeechPlaybackText.continueLabel());
        assertEquals("⏸ 暂停", SpeechPlaybackText.pauseLabel());
    }
}