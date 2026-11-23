package com.linyuan.app.voice;

/**
 * 离线语音识别（OfflineAsr）自检结果的两条文案（r605 收口）。
 */
public final class OfflineAsrText {

    private OfflineAsrText() {
    }

    public static String modelLoaded(String modelFile) {
        return "模型已加载（" + modelFile + "）";
    }

    public static String loadFailed(Throwable error) {
        return "加载失败: " + error;
    }
}