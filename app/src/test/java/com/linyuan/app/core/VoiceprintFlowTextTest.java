package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 声纹录音流程文案的行为测试。 */
public class VoiceprintFlowTextTest {

    @Test
    public void selfCheckToastKeepsResult() {
        assertEquals("端上声纹自检：ok", VoiceprintText.selfCheckToast("ok"));
    }

    @Test
    public void selfCheckToastKeepsNullAsText() {
        assertEquals("端上声纹自检：null", VoiceprintText.selfCheckToast(null));
    }

    @Test
    public void selfCheckStatusKeepsResult() {
        assertEquals("自检 ok", VoiceprintText.selfCheckStatus("ok"));
    }

    @Test
    public void busyRecordingIsExact() {
        assertEquals("正在录音中，请稍候", VoiceprintText.busyRecording());
    }

    @Test
    public void micPermissionIsExact() {
        assertEquals("需要先允许麦克风权限", VoiceprintText.micPermission());
    }

    @Test
    public void listeningIsExact() {
        assertEquals("正在听… 说完请停一下", VoiceprintText.listening());
    }

    @Test
    public void tooShortIsExact() {
        assertEquals("太短了，请再说一句", VoiceprintText.tooShort());
    }

    @Test
    public void analyzingIsExact() {
        assertEquals("正在分析声音…", VoiceprintText.analyzing());
    }

    @Test
    public void enrollProgressCountsNextSample() {
        assertEquals("第 2 句已录好 ✅ 请说第 3/3 句…", VoiceprintText.enrollProgress(2, 3));
    }

    @Test
    public void enrollProgressStartsAtOne() {
        assertEquals("第 0 句已录好 ✅ 请说第 1/3 句…", VoiceprintText.enrollProgress(0, 3));
    }

    @Test
    public void enrollButtonIsExact() {
        assertEquals("🎙 注册声纹", VoiceprintText.enrollButton());
    }

    @Test
    public void testButtonIsExact() {
        assertEquals("✔️ 测试", VoiceprintText.testButton());
    }

    @Test
    public void clearedIsExact() {
        assertEquals("声纹已清除", VoiceprintText.cleared());
    }
}