package com.linyuan.app.data;

/**
 * 手机感知库读写的失败日志与应用名兜底（r576 收口）。
 *
 * <p>每条 DAO 失败日志一个方法（写入/读取/聚合/统计/归档清理/清空 × 各表），
 * 查不到应用名的聚合键用「未知应用」。
 */
public final class PhoneStoreText {

    private PhoneStoreText() {
    }

    public static String writeEventsFailed(String message) {
        return "写 phone_events 失败: " + message;
    }

    public static String writeBucketsFailed(String message) {
        return "写 phone_buckets 失败: " + message;
    }

    public static String writeSnapshotsFailed(String message) {
        return "写 phone_snapshots 失败: " + message;
    }

    public static String readBucketsFailed(String message) {
        return "读 phone_buckets 失败: " + message;
    }

    public static String aggregateBucketsFailed(String message) {
        return "聚合 phone_buckets 失败: " + message;
    }

    public static String appTotalsFailed(String message) {
        return "统计 App 合计失败: " + message;
    }

    public static String readSnapshotsFailed(String message) {
        return "读 phone_snapshots 失败: " + message;
    }

    public static String writeCallsFailed(String message) {
        return "写 phone_calls 失败: " + message;
    }

    public static String readCallsFailed(String message) {
        return "读 phone_calls 失败: " + message;
    }

    public static String rollupFailed(String message) {
        return "归档/清理手机感知失败: " + message;
    }

    public static String clearFailed(String message) {
        return "清空手机感知失败: " + message;
    }

    public static String writeNotificationsFailed(String message) {
        return "写 phone_notifications 失败: " + message;
    }

    public static String readNotificationsFailed(String message) {
        return "读 phone_notifications 失败: " + message;
    }

    public static String unknownApp() {
        return "未知应用";
    }
}