package com.linyuan.app.core;

/** 能力未就绪或权限不足时的用户提示。 */
public final class FeatureGateText {

    private FeatureGateText() { }

    public static String noChineseVoice() {
        return "本机没有可用中文语音";
    }

    public static String ttsInitFailed() {
        return "语音合成初始化失败";
    }

    public static String micPermission() {
        return "需要麦克风权限才能语音通话";
    }

    public static String cameraPermission() {
        return "未获得相机权限，无法拍照";
    }

    public static String busyCannotSpeak() {
        return "正在生成回复，请稍后再说话";
    }
}