package com.linyuan.app.voice;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定离线识别自检的两条结果文案。 */
public class OfflineAsrTextTest {

    @Test
    public void modelLoadedCarriesFileName() {
        assertEquals("模型已加载（model.int8.onnx）", OfflineAsrText.modelLoaded("model.int8.onnx"));
    }

    @Test
    public void loadFailureCarriesThrowable() {
        assertEquals("加载失败: java.lang.IllegalStateException: boom",
                OfflineAsrText.loadFailed(new IllegalStateException("boom")));
    }
}