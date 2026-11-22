package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import android.speech.SpeechRecognizer;

import org.junit.Test;

/** Behavior tests for the speech-recognizer error mapping. */
public class SpeechErrorTextTest {

    @Test
    public void insufficientPermissionSaysNoMicrophone() {
        assertEquals("没有麦克风权限",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS));
    }

    @Test
    public void networkErrorSuggestsTypingInstead() {
        assertEquals("语音识别网络失败，可改用文字输入",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_NETWORK));
    }

    @Test
    public void audioErrorPointsAtTheMicrophone() {
        assertEquals("录音失败，请检查麦克风",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_AUDIO));
    }

    @Test
    public void timeoutAsksTheUserToTryAgain() {
        assertEquals("没有听清，请再试一次",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_SPEECH_TIMEOUT));
    }

    @Test
    public void busyRecognizerAsksTheUserToWait() {
        assertEquals("语音服务正忙，请稍后再试",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_RECOGNIZER_BUSY));
    }

    @Test
    public void noMatchReportsNoRecognizedText() {
        assertEquals("没有匹配到文字",
                SpeechErrorText.describe(SpeechRecognizer.ERROR_NO_MATCH));
    }

    @Test
    public void unknownCodeKeepsTheDiagnosticNumber() {
        assertEquals("语音识别出错，代码 5", SpeechErrorText.describe(5));
        assertEquals("语音识别出错，代码 0", SpeechErrorText.describe(0));
    }
}