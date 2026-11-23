package com.linyuan.app.voice;

import android.content.Context;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.HomophoneReplacerConfig;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.WaveData;
import com.k2fsa.sherpa.onnx.WaveReader;

import java.io.File;

/**
 * 端上离线语音转文字：sherpa-onnx + SenseVoice Small（用户 2026-10-20 定案）。
 *
 * <p>引擎（sherpa-onnx）本来就在工程里 —— 声纹识别用的是同一个库；这里只是多挂一个
 * ASR 模型。模型文件在 assets/sensevoice/：model.int8.onnx（约 230MB）+ tokens.txt。
 *
 * <p>为什么用它：通话要低延迟、量大，走云端既烧额度又受网络影响。离线零延迟、零额度、
 * 不联网。代价是 APK 变大（模型必须打进包里）。
 *
 * <p>和 {@link VoiceprintManager} 一样，识别器很重（要加载 230MB 模型），所以**懒加载 +
 * 单例缓存**：第一次调用会花一两秒，之后复用同一个实例。
 */
public class OfflineAsr {

    /** 模型目录（assets 下）。 */
    private static final String MODEL_DIR = "sensevoice";
    private static final String MODEL_FILE = MODEL_DIR + "/model.int8.onnx";
    private static final String TOKENS_FILE = MODEL_DIR + "/tokens.txt";

    private static final int NUM_THREADS = 2;

    /** 全局单例：识别器很重（230MB 模型），进程内只留一份。 */
    private static volatile OfflineAsr sInstance;

    private final Context context;
    private OfflineRecognizer recognizer;

    public OfflineAsr(Context context) {
        this.context = context.getApplicationContext();
    }

    /** 应用启动时调一次，把 app context 存下来（之后 {@link #get()} 就能用）。 */
    public static void init(Context c) {
        if (sInstance == null) {
            synchronized (OfflineAsr.class) {
                if (sInstance == null) sInstance = new OfflineAsr(c);
            }
        }
    }

    /** 拿全局实例；没 {@link #init} 过就是 null。 */
    public static OfflineAsr get() {
        return sInstance;
    }

    private synchronized OfflineRecognizer recognizer() {
        if (recognizer != null) return recognizer;

        OfflineSenseVoiceModelConfig senseVoice = new OfflineSenseVoiceModelConfig();
        senseVoice.setModel(MODEL_FILE);
        senseVoice.setLanguage("zh");              // 主要说中文；模型本身也认英/日/韩/粤
        senseVoice.setUseInverseTextNormalization(true);   // 数字/日期规范化（"50" 而不是"五零"）

        OfflineModelConfig modelConfig = new OfflineModelConfig();
        modelConfig.setSenseVoice(senseVoice);
        modelConfig.setTokens(TOKENS_FILE);
        modelConfig.setNumThreads(NUM_THREADS);
        modelConfig.setDebug(false);
        modelConfig.setProvider("cpu");

        OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        config.setFeatConfig(new FeatureConfig(16000, 80, 0f));   // 16kHz / 80 维 fbank / 不加抖动
        config.setModelConfig(modelConfig);
        config.setDecodingMethod("greedy_search");
        config.setHr(new HomophoneReplacerConfig());

        recognizer = new OfflineRecognizer(context.getAssets(), config);
        return recognizer;
    }

    /** 提前把模型加载进内存（首次会慢），失败就抛。 */
    public void warmUp() throws Exception {
        recognizer();
    }

    /**
     * 把一个 wav 文件转成文字。空音频 / 识别不出内容时返回空串。
     *
     * <p>wav 必须是 16kHz 单声道 PCM —— 通话的 VAD（{@link VoiceActivityDetector}）录出来的
     * 正好是这个格式，所以这里不用重采样。
     */
    public String transcribe(File wavFile) throws Exception {
        WaveData data = WaveReader.Companion.readWave(wavFile.getAbsolutePath());
        OfflineRecognizer rec = recognizer();
        OfflineStream stream = rec.createStream();
        try {
            stream.acceptWaveform(data.getSamples(), data.getSampleRate());
            rec.decode(stream);
            OfflineRecognizerResult r = rec.getResult(stream);
            if (r == null) return "";
            String text = r.getText();
            return text == null ? "" : text.trim();
        } finally {
            try { stream.release(); } catch (Throwable ignored) { }
        }
    }

    /** 释放模型占的内存（内存紧张时或退出通话后可调）。 */
    public synchronized void release() {
        if (recognizer != null) {
            try { recognizer.release(); } catch (Throwable ignored) { }
            recognizer = null;
        }
    }

    /** 自检：加载模型 + 识别 assets 里的一段测试音频，返回结果文字。 */
    public String selfTest() {
        try {
            recognizer();
            return OfflineAsrText.modelLoaded(MODEL_FILE);
        } catch (Throwable t) {
            return OfflineAsrText.loadFailed(t);
        }
    }
}
