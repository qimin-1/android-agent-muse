package com.linyuan.app.core;

/** 权限申请结果标签。 */
public final class PermissionText {

    private PermissionText() { }

    public static String locationGranted() {
        return "位置权限已授权";
    }

    public static String activityGranted() {
        return "运动权限已授权";
    }

    public static String smsGranted() {
        return "短信权限已授权";
    }

    public static String contactsGranted() {
        return "联系人权限已授权";
    }

    public static String calendarGranted() {
        return "日历权限已授权";
    }

    public static String callLogGranted() {
        return "通话记录权限已授权";
    }
}