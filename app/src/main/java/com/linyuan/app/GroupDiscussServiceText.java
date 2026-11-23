package com.linyuan.app;

/**
 * 群聊讨论保活服务（GroupDiscussService）的启动日志与前台通知文案（r600 收口）。
 */
public final class GroupDiscussServiceText {

    private GroupDiscussServiceText() {
    }

    public static String startFailed(String message) {
        return "启动讨论保活服务失败: " + message;
    }

    public static String foregroundFailed(String message) {
        return "讨论保活 startForeground 失败: " + message;
    }

    public static String channelName() {
        return "群聊讨论进行中";
    }

    public static String channelDescription() {
        return "群聊多角色讨论运行期间的保活通知，讨论结束自动消失";
    }

    public static String notificationTitle() {
        return "群聊讨论进行中";
    }

    public static String notificationText() {
        return "专家们在后台讨论，可放心锁屏；结束后自动停止";
    }
}