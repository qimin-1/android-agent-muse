package com.linyuan.app.core;

/** 一次性数据维护与睡眠整理的诊断文案。 */
public final class MaintenanceLogText {

    private MaintenanceLogText() { }

    public static String memoryRestored(int count) {
        return "已恢复被误归档的记忆 " + count + " 条";
    }

    public static String memoryRestoreFailed(String message) {
        return "修复误归档失败: " + message;
    }

    public static String searchLimitRaised() {
        return "搜索每分钟上限由旧默认 6 抬到 30";
    }

    public static String searchLimitRaiseFailed(String message) {
        return "抬升搜索每分钟上限失败: " + message;
    }

    public static String groupWebEnabled(int count) {
        return "已为 " + count + " 个群聊角色打开联网";
    }

    public static String groupWebEnableFailed(String message) {
        return "打开群聊联网失败: " + message;
    }

    public static String orphanRowsCleaned(int count) {
        return "清理已删群聊的孤儿数据：" + count + " 行";
    }

    public static String orphanCleanFailed(String message) {
        return "清理孤儿数据失败: " + message;
    }

    public static String sleepArchiveDone(int count) {
        return "睡眠整理：归档 " + count + " 条";
    }

    public static String sleepArchiveFailed(String message) {
        return "睡眠整理失败: " + message;
    }
}