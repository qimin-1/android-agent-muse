package com.linyuan.app.voice;

import java.io.File;

/**
 * 语音合成的「插座」。
 *
 * <p><b>本开源版不内置任何语音合成实现</b>——既不接入任何厂商的语音服务，也不包含任何
 * 非官方接口的地址、凭据或签名算法。语音合成要工作，必须由使用方自己提供一个
 * {@link Provider} 实现，并在 App 启动时调用 {@link #install(Provider)} 装上去。
 *
 * <p>实现方式由你决定：阿里云、腾讯云、火山、任意 OpenAI 兼容的
 * {@code POST /v1/audio/speech} 服务，或者你自己解决的其他方案。示例（草稿，不是可运行代码）：
 *
 * <pre>{@code
 * Tts.install((text, voice, out) -> {
 *     // 1. 用你自己的服务把 text 合成为音频
 *     // 2. 把音频字节写入 out
 *     // 3. 返回写入的文件路径
 *     return out.getAbsolutePath();
 * });
 * }</pre>
 *
 * <p>建议的安装位置：自定义 {@code Application} 的 {@code onCreate()}，或 {@code MainActivity}
 * 里足够早的位置（早于任何一次点「播放」或进入通话）。详见 README 的「语音」一节。
 */
public final class Tts {

    /**
     * 语音合成实现。实现者负责把文本合成为音频文件，并返回实际写出的文件路径。
     *
     * <p>约定：
     * <ul>
     *   <li>写出的音频应当能被 Android 的 {@code MediaPlayer} 直接播放（mp3 / wav / ogg 等均可）；</li>
     *   <li>失败时抛出异常——调用方会把它原样展示给用户，不做静默降级；</li>
     *   <li>实现会在后台线程被调用，可以放心做网络请求。</li>
     * </ul>
     */
    public interface Provider {
        /**
         * @param text  要合成的文本（已做过朗读清洗，可直接使用）
         * @param voice 期望的音色，可为 {@code null}（由实现自行决定默认音色）
         * @param out   调用方给出的输出文件路径，实现应写入该文件（也可自行换扩展名后返回新路径）
         * @return 实际写出的音频文件绝对路径
         */
        String synthesize(String text, String voice, File out) throws Exception;
    }

    private static volatile Provider provider;

    private Tts() { }

    /** 装上你自己的合成实现。传 {@code null} 可卸载。 */
    public static void install(Provider p) {
        provider = p;
    }

    /** 是否已经装上实现。没装时界面会提示「语音合成未接入」。 */
    public static boolean isAvailable() {
        return provider != null;
    }

    /**
     * 合成一段语音。
     *
     * @throws IllegalStateException 尚未 {@link #install(Provider)} 时抛出
     */
    public static String synthesize(String text, String voice, File out) throws Exception {
        Provider p = provider;
        if (p == null) {
            throw new IllegalStateException(
                    "语音合成未接入：本开源版不内置任何语音合成实现。"
                            + "请自行实现 Tts.Provider，并在 App 启动时调用 Tts.install() 装入"
                            + "（见 README「语音」一节）。");
        }
        return p.synthesize(text, voice, out);
    }
}