package com.linyuan.app.core;

/**
 * 唤醒屏幕（ScreenWake）的失败日志（r605 收口）。
 */
public final class ScreenWakeText {

    private ScreenWakeText() {
    }

    public static String screenOnFailed(String message) {
        return "点亮屏幕失败: " + message;
    }
}