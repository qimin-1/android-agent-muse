package com.linyuan.app.core;

/** TTS 播报状态行文案。 */
public final class TtsStatusText {

    private TtsStatusText() { }

    public static String playing() {
        return "正在播放回答";
    }

    public static String saveDone() {
        return "回答已保存，可随时播放";
    }

    public static String replayDone() {
        return "回放完成";
    }

    public static String answerDone() {
        return "回答完成";
    }

    public static String error(boolean save) {
        return save ? "语音保存失败，仍可重播文字" : "语音播放失败";
    }
}