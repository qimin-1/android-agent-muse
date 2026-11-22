package com.linyuan.app.core;

import android.speech.SpeechRecognizer;

/**
 * User-facing text for platform speech-recognizer errors.
 *
 * <p>Kept out of MainActivity so every error code's wording is covered by a JVM
 * unit test, and so the default branch's diagnostic code stays consistent.
 */
public final class SpeechErrorText {

    private SpeechErrorText() { }

    /** Maps {@link SpeechRecognizer} error codes to a short Chinese message. */
    public static String describe(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "没有麦克风权限";
            case SpeechRecognizer.ERROR_NETWORK:
                return "语音识别网络失败，可改用文字输入";
            case SpeechRecognizer.ERROR_AUDIO:
                return "录音失败，请检查麦克风";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "没有听清，请再试一次";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "语音服务正忙，请稍后再试";
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "没有匹配到文字";
            default:
                return "语音识别出错，代码 " + error;
        }
    }
}