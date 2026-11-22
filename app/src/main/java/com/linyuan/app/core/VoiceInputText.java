package com.linyuan.app.core;

/** 语音输入状态行与提示文案。 */
public final class VoiceInputText {

    private VoiceInputText() { }

    public static String listening() {
        return "正在听…";
    }

    public static String stopped() {
        return "语音已停止";
    }

    public static String noMatchRetry() {
        return "没有听清，请再试一次";
    }

    public static String transcribing() {
        return "正在转写…";
    }

    public static String noText() {
        return "没有识别到文字";
    }

    public static String transcribeFailed(String message) {
        return "云端转写失败：" + message + "，可改用文字输入";
    }

    public static String transcribeFailedStatus() {
        return "转写失败";
    }

    public static String startFailed(String message) {
        return "无法启动语音识别：" + message;
    }

    public static String imeOnly() {
        return "语音转文字由输入法支持，无需 App 内录音";
    }
}