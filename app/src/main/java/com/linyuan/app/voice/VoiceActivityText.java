package com.linyuan.app.voice;

/**
 * 麦克风采集失败与两句「已忽略」的提示（r594 收口）：权限缺失、启动失败、
 * 初始化不可用/异常、读取错误码、环境声与人声判定、保存录音失败。
 *
 * <p>失败提示以「：」结尾，调用方直接拼异常消息。
 */
public final class VoiceActivityText {

    private VoiceActivityText() {
    }

    public static String micPermissionMissing() {
        return "缺少麦克风权限";
    }

    public static String recordStartFailed() {
        return "录音启动失败：";
    }

    public static String micInitUnavailable() {
        return "无法初始化麦克风";
    }

    public static String micInitFailed() {
        return "麦克风初始化失败：";
    }

    public static String micReadFailed(int errorCode) {
        return "麦克风读取失败（错误码 " + errorCode + "），已停止采集";
    }

    public static String ambientIgnored() {
        return "环境声，已忽略";
    }

    public static String notSpeechIgnored() {
        return "不是人声，已忽略";
    }

    public static String saveRecordFailed() {
        return "保存录音失败：";
    }
}