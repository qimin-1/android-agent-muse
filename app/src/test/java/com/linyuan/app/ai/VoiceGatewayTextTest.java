package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r602：锁定语音网关的转写日志与失败提示。 */
public class VoiceGatewayTextTest {

    @Test
    public void transcribeDoneCarriesMillisAndSnippet() {
        assertEquals("离线转写 120ms：你好", VoiceGatewayText.transcribeDone(120, "你好"));
    }

    @Test
    public void failuresAreExact() {
        assertEquals("离线转写没有识别出内容（可能没听清，请再说一次）",
                VoiceGatewayText.emptyResult());
        assertEquals("离线转写模型未就绪（OfflineAsr 未初始化）", VoiceGatewayText.notReady());
    }

    @Test
    public void synthFailureCarriesCause() {
        assertEquals("Edge-TTS 失败：boom", VoiceGatewayText.synthFailed("boom"));
        assertTrue(VoiceGatewayText.synthFailed("x").endsWith("x"));
    }
}