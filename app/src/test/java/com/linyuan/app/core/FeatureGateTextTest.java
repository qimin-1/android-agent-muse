package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 能力/权限提示文案的行为测试。 */
public class FeatureGateTextTest {

    @Test
    public void noChineseVoiceIsExact() {
        assertEquals("本机没有可用中文语音", FeatureGateText.noChineseVoice());
    }

    @Test
    public void ttsInitFailedIsExact() {
        assertEquals("语音合成初始化失败", FeatureGateText.ttsInitFailed());
    }

    @Test
    public void micPermissionIsExact() {
        assertEquals("需要麦克风权限才能语音通话", FeatureGateText.micPermission());
    }

    @Test
    public void cameraPermissionIsExact() {
        assertEquals("未获得相机权限，无法拍照", FeatureGateText.cameraPermission());
    }

    @Test
    public void busyCannotSpeakIsExact() {
        assertEquals("正在生成回复，请稍后再说话", FeatureGateText.busyCannotSpeak());
    }
}