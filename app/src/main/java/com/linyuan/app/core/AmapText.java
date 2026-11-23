package com.linyuan.app.core;

/**
 * 高德 SDK 初始化的日志与签名提示（r591 收口）：四类隐私合规失败、四类 Key 设置失败、
 * 初始化完成、读签名失败，以及设置页那句「本机签名 SHA1」提示。
 *
 * <p>日志前缀自带冒号与空格，调用方直接拼异常对象。
 */
public final class AmapText {

    private AmapText() {
    }

    public static String privacyMapFailed() {
        return "地图隐私合规失败: ";
    }

    public static String privacyNaviFailed() {
        return "导航隐私合规失败: ";
    }

    public static String privacyLocationFailed() {
        return "定位隐私合规失败: ";
    }

    public static String privacySearchFailed() {
        return "搜索隐私合规失败: ";
    }

    public static String keyMapFailed() {
        return "地图 Key 设置失败: ";
    }

    public static String keyNaviFailed() {
        return "导航 Key 设置失败: ";
    }

    public static String keyLocationFailed() {
        return "定位 Key 设置失败: ";
    }

    public static String keySearchFailed() {
        return "搜索 Key 设置失败: ";
    }

    public static String initDone(boolean keySet) {
        return "高德 SDK 初始化完成（Key " + (keySet ? "已设置" : "空") + "）";
    }

    public static String signatureReadFailed() {
        return "读签名失败: ";
    }

    public static String signingHintNoKey() {
        return "本机签名 SHA1 见设置页「内置地图」一栏（可点一下复制）";
    }

    public static String signingHint(String sha1) {
        return "本机签名 SHA1 是 " + sha1 + "（设置页可点一下复制）";
    }
}