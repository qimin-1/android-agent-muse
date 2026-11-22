package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** TTS 播报状态行文案的行为测试。 */
public class TtsStatusTextTest {

    @Test
    public void playingIsExact() {
        assertEquals("正在播放回答", TtsStatusText.playing());
    }

    @Test
    public void saveDoneIsExact() {
        assertEquals("回答已保存，可随时播放", TtsStatusText.saveDone());
    }

    @Test
    public void replayDoneIsExact() {
        assertEquals("回放完成", TtsStatusText.replayDone());
    }

    @Test
    public void answerDoneIsExact() {
        assertEquals("回答完成", TtsStatusText.answerDone());
    }

    @Test
    public void errorOnSaveBranch() {
        assertEquals("语音保存失败，仍可重播文字", TtsStatusText.error(true));
    }

    @Test
    public void errorOnPlaybackBranch() {
        assertEquals("语音播放失败", TtsStatusText.error(false));
    }
}