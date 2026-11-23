package com.linyuan.app.core;

import java.util.Locale;

/** 声纹注册区的状态、录音提示与完成文案。 */
public final class VoiceprintText {

    private VoiceprintText() { }

    public static String statusLabel(boolean ready, double threshold) {
        return ready ? "已注册 ✅（阈值 " + formatThreshold(threshold) + "）" : "未注册";
    }

    public static String recordingButton() {
        return "🎙 录音中…";
    }

    public static String capturePrompt(boolean enroll) {
        return enroll
                ? "注册需录 3 句话（每句 1-2 秒）。第 1/3 句，请说…"
                : "开始录音… 说一句话，测匹配度";
    }

    public static String qualityHint(double minSimilarity) {
        if (minSimilarity >= 0.7) {
            return "注册质量良好";
        }
        if (minSimilarity >= 0.55) {
            return "注册质量一般，建议在安静处重录";
        }
        return "注册质量偏低，建议在安静处重录";
    }

    public static String enrollDone(int samples, double threshold, String quality) {
        return "已注册 ✅（" + samples + " 句平均，阈值自动 " + formatThreshold(threshold)
                + "，" + quality + "）。请点「✔️ 测试」验证";
    }

    public static String selfCheckToast(String result) {
        return "端上声纹自检：" + result;
    }

    public static String selfCheckStatus(String result) {
        return "自检 " + result;
    }

    public static String busyRecording() {
        return "正在录音中，请稍候";
    }

    public static String micPermission() {
        return "需要先允许麦克风权限";
    }

    public static String listening() {
        return "正在听… 说完请停一下";
    }

    public static String tooShort() {
        return "太短了，请再说一句";
    }

    public static String analyzing() {
        return "正在分析声音…";
    }

    /** 注册进度：第 recorded 句已录好，下一句是 recorded+1/total。 */
    public static String enrollProgress(int recorded, int total) {
        return "第 " + recorded + " 句已录好 ✅ 请说第 " + (recorded + 1) + "/" + total + " 句…";
    }

    public static String enrollButton() {
        return "🎙 注册声纹";
    }

    public static String testButton() {
        return "✔️ 测试";
    }

    public static String cleared() {
        return "声纹已清除";
    }

    private static String formatThreshold(double threshold) {
        return String.format(Locale.CHINA, "%.2f", threshold);
    }

    public static String retry(String reason) {
        return reason + " 请再试一次";
    }

    public static String analyzeTimeoutMessage() {
        return "声纹分析超时（模型可能仍在加载，请再试一次）";
    }

    public static String processingFailed(String message) {
        return "声纹处理失败：" + message;
    }

    public static String matchResult(int percent, boolean ok, double threshold) {
        return "匹配度 " + percent + "% — "
                + (ok ? "✅ 是主人的声音"
                : "❌ 不像主人（低于阈值 "
                        + String.format(java.util.Locale.getDefault(), "%.2f", threshold) + "）");
    }

    public static String noSpeech() {
        return "听不到说话声，已自动取消（请靠近手机再说）";
    }

    public static String noSamples() {
        return "没录到有效声音，请重新注册";
    }

    public static String analyzeTimeoutLabel() {
        return "声纹分析超时";
    }

    public static String rejected(int percent) {
        return "声纹不匹配（" + percent + "%），已忽略";
    }
}
