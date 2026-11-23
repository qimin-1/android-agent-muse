package com.linyuan.app.core;

/**
 * 本地加密存储（SecretBox）的两条降级日志（r604 收口）。
 */
public final class SecretBoxText {

    private SecretBoxText() {
    }

    public static String encryptFallback(Throwable error) {
        return "加密不可用，退回明文存储: " + error;
    }

    public static String decryptFailed(Throwable error) {
        return "解密失败: " + error;
    }
}