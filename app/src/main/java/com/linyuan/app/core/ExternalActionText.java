package com.linyuan.app.core;

/** 打开应用、拨号与网页链接失败的用户提示。 */
public final class ExternalActionText {

    private ExternalActionText() { }

    public static String appOpenFailed(String message) {
        return "打开应用失败：" + message;
    }

    public static String dialPermissionMissing() {
        return "未授予直接拨号权限，已打开拨号盘，请手动按拨打";
    }

    public static String dialFailed(String message) {
        return "拨号失败：" + message;
    }

    public static String webUrlMissing() {
        return "这个网页没有地址";
    }

    public static String webOpenFailed(String message) {
        return "打不开这个网页：" + message;
    }
}