package com.linyuan.app.ai;

/**
 * 语音网关（VoiceGateway）的离线转写日志、失败提示与合成异常前缀（r602 收口）。
 */
public final class VoiceGatewayText {

    private VoiceGatewayText() {
    }

    public static String transcribeDone(long ms, String snippet) {
        return "离线转写 " + ms + "ms：" + snippet;
    }

    public static String emptyResult() {
        return "离线转写没有识别出内容（可能没听清，请再说一次）";
    }

    public static String notReady() {
        return "离线转写模型未就绪（OfflineAsr 未初始化）";
    }

    public static String synthFailed(String message) {
        return "Edge-TTS 失败：" + message;
    }
}