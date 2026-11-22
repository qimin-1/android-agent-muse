package com.linyuan.app.core;

/** 通知与系统岛降级时的诊断文案。 */
public final class IslandLogText {

    private IslandLogText() { }

    public static String notifyFailed(String message) {
        return "单聊提醒失败: " + message;
    }

    public static String islandUnavailableFallback(Throwable error) {
        return "系统岛不可用，回退应用内岛: " + error;
    }

    public static String backgroundPinFailed(Throwable error) {
        return "退后台开桌面常驻失败: " + error;
    }

    public static String callToggleFailed(Throwable error) {
        return "通话岛开关失败: " + error;
    }

    public static String foregroundUnpinFailed(Throwable error) {
        return "回前台关桌面常驻失败: " + error;
    }
}