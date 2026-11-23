package com.linyuan.app.assistant;

/**
 * 子智能体服务商仓库（AsstProviderStore）的两条读写日志与模型数后缀（r604 收口）。
 */
public final class AsstProviderStoreText {

    private AsstProviderStoreText() {
    }

    public static String readFailed(String message) {
        return "子智能体服务商读不出来，当成还没有: " + message;
    }

    public static String writeFailed(String message) {
        return "子智能体服务商写不进去: " + message;
    }

    public static String modelCountSuffix(int count) {
        return "（" + count + " 个模型）";
    }
}