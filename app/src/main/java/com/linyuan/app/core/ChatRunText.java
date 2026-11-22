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

    public static String liveAnalyzingDocument() {
        return "⏳ 正在分析文档…";
    }

    public static String liveGenerating() {
        return "⏳ 正在生成…";
    }

    public static String liveRecognizingImage() {
        return "⏳ 正在识别图片…";
    }

    public static String liveOrganizingImage() {
        return "⏳ 正在整理…";
    }

    public static String liveViewingImage() {
        return "⏳ 正在看图…";
    }

    public static String liveLoadingContext() {
        return "⏳ 正在加载记忆与上下文…";
    }

    public static String liveStreamFallback() {
        return "⏳ 流式不可用，改用完整回复模式（要等生成完才显示）…";
    }

    public static String liveRateLimitedRetry() {
        return "⏳ 接口限流，重试中（若仍不行会自动改用完整回复模式）…";
    }

    public static String liveRateLimitedFallback() {
        return "⏳ 仍在限流，改用完整回复模式（要等生成完才显示）…";
    }

    public static String liveRequestFailed(String error) {
        return "⚠️ 请求失败：" + error;
    }

    public static String livePausedNoContent() {
        return "（已暂停，还没有生成内容）";
    }

    public static String readImageFailed(String message) {
        return "读图失败: " + message;
    }

    public static String imageDirectMode(String b64len) {
        return "模式=主模型直传图片 b64len=" + b64len;
    }

    public static String imageAuxVisionMode(String b64len) {
        return "模式=辅助视觉模型 describeImage b64len=" + b64len;
    }

    public static String imageMainFallback(String message) {
        return "主模型识图失败，回退辅助视觉模型：" + message;
    }

    public static String imageAuxFailed(String message) {
        return "回退辅助视觉模型也失败: " + message;
    }
}