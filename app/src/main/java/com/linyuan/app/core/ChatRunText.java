package com.linyuan.app.core;

/** 一次对话运行中的状态行与图片识别提示。 */
public final class ChatRunText {

    private ChatRunText() { }

    public static String busyGenerating() {
        return "正在生成回复，请稍等";
    }

    public static String thinking() {
        return "正在思考…";
    }

    public static String recognizingImage() {
        return "正在识别图片…";
    }

    public static String auxVisionFallback() {
        return "主模型不接受图片，这次改用辅助视觉模型识别";
    }

    public static String imageFailedStatus() {
        return "图片识别失败";
    }

    public static String imageFailed(String message) {
        return "图片识别失败：" + message + "，可改文字提问";
    }

    public static String replyDonePlayback() {
        return "回复完成，点播放可听语音";
    }

    public static String speaking() {
        return "正在播报…";
    }

    public static String readingReply() {
        return "正在朗读回复…";
    }

    public static String callActiveStatus() {
        return "通话中，AI 回复将自动朗读";
    }
}