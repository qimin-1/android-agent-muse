package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 声纹注册区文案的行为测试。 */
public class VoiceprintTextTest {

    @Test
    public void statusSaysNotRegisteredWhenNotReady() {
        assertEquals("未注册", VoiceprintText.statusLabel(false, 0.85));
    }

    @Test
    public void statusShowsThresholdWithTwoDecimals() {
        assertEquals("已注册 ✅（阈值 0.85）", VoiceprintText.statusLabel(true, 0.85));
        assertEquals("已注册 ✅（阈值 0.80）", VoiceprintText.statusLabel(true, 0.8));
    }

    @Test
    public void statusRoundsThreshold() {
        assertEquals("已注册 ✅（阈值 0.86）", VoiceprintText.statusLabel(true, 0.856));
    }

    @Test
    public void recordingButtonIsFixed() {
        assertEquals("🎙 录音中…", VoiceprintText.recordingButton());
    }

    @Test
    public void capturePromptForEnrollment() {
        assertEquals("注册需录 3 句话（每句 1-2 秒）。第 1/3 句，请说…",
                VoiceprintText.capturePrompt(true));
    }

    @Test
    public void capturePromptForVerification() {
        assertEquals("开始录音… 说一句话，测匹配度", VoiceprintText.capturePrompt(false));
    }

    @Test
    public void qualityHintHasThreeBuckets() {
        assertEquals("注册质量良好", VoiceprintText.qualityHint(0.7));
        assertEquals("注册质量一般，建议在安静处重录", VoiceprintText.qualityHint(0.69));
        assertEquals("注册质量一般，建议在安静处重录", VoiceprintText.qualityHint(0.55));
        assertEquals("注册质量偏低，建议在安静处重录", VoiceprintText.qualityHint(0.54));
    }

    @Test
    public void enrollDoneShowsSamplesThresholdAndQuality() {
        assertEquals("已注册 ✅（3 句平均，阈值自动 0.87，注册质量良好）。请点「✔️ 测试」验证",
                VoiceprintText.enrollDone(3, 0.87, "注册质量良好"));
    }

    @Test
    public void enrollDoneKeepsZeroSamplesVerbatim() {
        assertEquals("已注册 ✅（0 句平均，阈值自动 0.00，注册质量偏低，建议在安静处重录）。请点「✔️ 测试」验证",
                VoiceprintText.enrollDone(0, 0.0, "注册质量偏低，建议在安静处重录"));
    }

    @Test
    public void retryKeepsReason() {
        assertEquals("匹配度偏低 请再试一次", VoiceprintText.retry("匹配度偏低"));
    }

    @Test
    public void retryKeepsNullAsText() {
        assertEquals("null 请再试一次", VoiceprintText.retry(null));
    }
}