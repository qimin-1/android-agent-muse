package com.linyuan.app.core;

/** 后台运行权限与签名信息的设置页文案。 */
public final class SystemPanelText {

    private SystemPanelText() { }

    public static String backgroundReady() {
        return "后台运行已就绪（熄屏不中断）";
    }

    public static String overlayHint() {
        return "请开启「显示在其他应用上层」，返回后再点一次本按钮设置熄屏";
    }

    public static String overlayManual() {
        return "请手动到 设置→应用→lin渊→悬浮窗 开启";
    }

    public static String sha1Block(String fingerprint, String packageName) {
        return "本机签名 SHA1：\n" + fingerprint + "\n包名：" + packageName;
    }

    public static String sha1Copied() {
        return "已复制 SHA1";
    }

    public static String overlayConfirmTitle() {
        return "开启后台运行";
    }

    public static String overlayConfirmBody() {
        return "需要先允许「显示在其他应用上层」。";
    }

    public static String overlayConfirmButton() {
        return "去开启";
    }
}