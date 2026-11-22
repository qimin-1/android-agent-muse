package com.linyuan.app.core;

/** 助手面板拉起、超时、网页与高德等外部能力的诊断文案。 */
public final class FeatureLogText {

    private FeatureLogText() { }

    public static String taskStartFailed(String message) {
        return "拉起主助手失败: " + message;
    }

    public static String taskStartedAfter(int waitedMs) {
        return "主助手已拉起（等了 " + waitedMs + "ms）";
    }

    public static String operationTimeout(String what, long timeoutMs) {
        return what + " 超时 " + timeoutMs + "ms";
    }

    public static String webOpenFailed(Throwable error) {
        return "打开网页失败: " + error;
    }

    public static String amapInitFailed(Throwable error) {
        return "高德初始化失败: " + error;
    }
}