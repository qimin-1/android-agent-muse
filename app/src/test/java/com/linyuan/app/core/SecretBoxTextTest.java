package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r604：锁定本地加密存储的两条降级日志。 */
public class SecretBoxTextTest {

    @Test
    public void encryptFallbackCarriesCause() {
        assertEquals("加密不可用，退回明文存储: java.lang.RuntimeException: boom",
                SecretBoxText.encryptFallback(new RuntimeException("boom")));
    }

    @Test
    public void decryptFailureCarriesCause() {
        assertEquals("解密失败: java.lang.RuntimeException: boom",
                SecretBoxText.decryptFailed(new RuntimeException("boom")));
    }
}