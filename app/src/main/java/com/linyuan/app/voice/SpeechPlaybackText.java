package com.linyuan.app.voice;

/**
 * 语音合成与播报的日志、状态行与按钮文案（r540 收口）。
 *
 * <p>通话流式朗读、消息回放、文件回放共用这一套说法：状态行告诉用户现在是在合成、
 * 播报还是回放，日志告诉排查者第几句失败、文件多大。改字必须同步改测试。
 */
public final class SpeechPlaybackText {

    private SpeechPlaybackText() {
    }

    // ==== 语音合成日志 ====

    public static String streamSynthFailedLog(String message) {
        return "流式合成失败（跳过这句继续）: " + message;
    }

    public static String synthThreadFailedLog(Throwable t) {
        return "合成线程异常: " + t;
    }

    // ==== 流式播报日志 ====

    public static String streamStartLog(String text, int durationMs) {
        return "▶ 开播[" + text + "] 时长=" + durationMs + "ms";
    }

    public static String streamDoneLog(String text) {
        return "✔ 播完[" + text + "]";
    }

    public static String streamErrorLog(int what, int extra, long bytes) {
        return "播报出错 what=" + what + " extra=" + extra + " 文件=" + bytes + "B";
    }

    public static String playFailedLog(String message) {
        return "播放失败: " + message;
    }

    // ==== 合成播报状态行 ====

    public static String noSpeakableText() {
        return "这条消息没有可朗读的文字";
    }

    public static String statusPlaying() {
        return "正在播放";
    }

    public static String ttsNotConfigured() {
        return "语音未配置（TTS），请先在设置里配置 TTS 或开启额度池";
    }

    public static String statusSynthesizing() {
        return "正在合成语音…";
    }

    public static String statusSynthesized() {
        return "已合成，正在播放";
    }

    public static String synthFailed(String message) {
        return "语音合成失败：" + message;
    }

    public static String statusSpeaking() {
        return "正在播报";
    }

    public static String statusSpeakDone() {
        return "播报完成";
    }

    public static String voiceFileUnplayable() {
        return "语音文件无法播放";
    }

    public static String voicePlayFailed(String message) {
        return "语音播放失败：" + message;
    }

    // ==== 回放状态行与按钮 ====

    public static String statusPaused() {
        return "已暂停";
    }

    public static String statusResume() {
        return "继续播放";
    }

    public static String statusReplaying() {
        return "正在回放";
    }

    public static String statusReplayDone() {
        return "回放完成";
    }

    public static String audioFileUnplayable() {
        return "音频文件无法播放";
    }

    public static String audioPlayFailed(String message) {
        return "音频播放失败：" + message;
    }

    public static String playButtonLabel() {
        return "▶ 播放";
    }

    public static String continueLabel() {
        return "▶ 继续";
    }

    public static String pauseLabel() {
        return "⏸ 暂停";
    }
}