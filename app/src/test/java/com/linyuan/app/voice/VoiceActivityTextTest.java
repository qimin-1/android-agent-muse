package com.linyuan.app.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r594：锁定麦克风采集的失败提示与两句忽略原因。 */
public class VoiceActivityTextTest {

    @Test
    public void permissionAndStartup() {
        assertEquals("缺少麦克风权限", VoiceActivityText.micPermissionMissing());
        assertEquals("录音启动失败：boom", VoiceActivityText.recordStartFailed() + "boom");
    }

    @Test
    public void initFailures() {
        assertEquals("无法初始化麦克风", VoiceActivityText.micInitUnavailable());
        assertEquals("麦克风初始化失败：boom", VoiceActivityText.micInitFailed() + "boom");
    }

    @Test
    public void readFailureCarriesErrorCode() {
        assertEquals("麦克风读取失败（错误码 -3），已停止采集", VoiceActivityText.micReadFailed(-3));
        assertTrue(VoiceActivityText.micReadFailed(7).contains("7"));
    }

    @Test
    public void ignoredReasons() {
        assertEquals("环境声，已忽略", VoiceActivityText.ambientIgnored());
        assertEquals("不是人声，已忽略", VoiceActivityText.notSpeechIgnored());
        assertEquals("保存录音失败：boom", VoiceActivityText.saveRecordFailed() + "boom");
    }
}