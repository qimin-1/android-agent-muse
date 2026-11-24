package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r410：能力/权限提示改走 FeatureGateText。 */
public class FeatureGateTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r639 起语音/TTS 的提示在 VoiceInputFlow。 */
    private static final Path FLOW = Path.of("src/main/java/com/linyuan/app/voice/VoiceInputFlow.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/FeatureGateText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesFeatureGateTexts() throws IOException {
        String src = read(ACTIVITY);
        String flow = read(FLOW);
        assertTrue(flow.contains("host.toast(FeatureGateText.noChineseVoice());"));
        assertTrue(flow.contains("host.toast(FeatureGateText.ttsInitFailed());"));
        assertTrue(flow.contains("host.toast(FeatureGateText.micPermission());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.FeatureGateText.cameraPermission());"));
        assertTrue(flow.contains("host.toast(FeatureGateText.busyCannotSpeak());"));

        assertFalse(src.contains("\"本机没有可用中文语音\""));
        assertFalse(src.contains("\"语音合成初始化失败\""));
        assertFalse(src.contains("\"需要麦克风权限才能语音通话\""));
        assertFalse(src.contains("\"未获得相机权限，无法拍照\""));
        assertFalse(src.contains("\"正在生成回复，请稍后再说话\""));
        assertFalse(flow.contains("\"正在生成回复，请稍后再说话\""));
    }

    @Test
    public void helperOwnsFeatureGateTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String noChineseVoice()"));
        assertTrue(src.contains("public static String ttsInitFailed()"));
        assertTrue(src.contains("public static String micPermission()"));
        assertTrue(src.contains("public static String cameraPermission()"));
        assertTrue(src.contains("public static String busyCannotSpeak()"));
        assertTrue(src.contains("需要麦克风权限"));
        assertTrue(src.contains("无法拍照"));
        assertFalse(src.contains("import android."));
    }
}