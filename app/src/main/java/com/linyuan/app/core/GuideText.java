package com.linyuan.app.core;

/** 引导、降级与诊断提示文案。 */
public final class GuideText {

    private GuideText() { }

    public static String sha1Unavailable() {
        return "（读取失败，可在电脑上执行 apksigner verify --print-certs 查看）";
    }

    public static String previewFailed(String message) {
        return "（生成预览失败：" + message + "）";
    }

    public static String noSuchSubagent(String who, String names) {
        return "没有叫「" + who + "」的子智能体。可用的有：\n" + names;
    }

    public static String subagentMissingErrorJson() {
        return "{\"success\":false,\"error\":\"没有这个子智能体\"}";
    }

    public static String statsFailed(String message) {
        return "统计没跑起来：" + message;
    }

    public static String batteryOptimizationHint() {
        return "请手动到 设置→电池→应用耗电管理 里把「lin渊」设为不限制";
    }
}