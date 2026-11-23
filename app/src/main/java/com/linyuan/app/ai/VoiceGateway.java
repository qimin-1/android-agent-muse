package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.voice.Tts;
import com.linyuan.app.voice.OfflineAsr;

import java.io.File;

/**
 * 语音出入口：第 335 轮从 AiClient 原样搬出的转写与合成两条末端适配。
 *
 * <p>转写只走端上离线 SenseVoice（零延迟、零额度、不联网），失败如实抛错、不静默回退云端——
 * 回退等于偷偷烧额度；合成走可插拔的 Tts.Provider，输出固定换成同名 .mp3。
 *
 * <p>本类不持有请求状态，也不碰聊天参数，只做「文件进 / 文本出」与「文本进 / 文件出」。
 */
public final class VoiceGateway {

    private VoiceGateway() { }

    public static String transcribeWav(AppSettings settings, File wavFile) throws Exception {
        // 端上离线转写（SenseVoice，用户 2026-10-20 定案）：通话走这条，零延迟、零额度、不联网。
        // 失败就如实抛错，不静默回退云端（回退等于偷偷烧额度）。
        OfflineAsr asr = OfflineAsr.get();
        if (asr != null) {
            long t0 = System.currentTimeMillis();
            String text = asr.transcribe(wavFile);
            android.util.Log.i("VC_ASR", VoiceGatewayText.transcribeDone(
                    System.currentTimeMillis() - t0,
                    text.length() > 60 ? text.substring(0, 60) + "…" : text));
            if (text != null && !text.isEmpty()) return text;
            throw new RuntimeException(VoiceGatewayText.emptyResult());
        }
        throw new RuntimeException(VoiceGatewayText.notReady());
    }

    public static String synthesize(AppSettings settings, String text, File outputFile) throws Exception {
        // 合成走可插拔的 Tts.Provider：开源版不内置任何厂商实现。
        File mp3 = new File(outputFile.getParentFile(),
                outputFile.getName().replaceAll("\\.[A-Za-z0-9]+$", "") + ".mp3");
        try {
            return Tts.synthesize(text, null, mp3);
        } catch (Throwable t) {
            throw new RuntimeException(VoiceGatewayText.synthFailed(t.getMessage()), t);
        }
    }
}
