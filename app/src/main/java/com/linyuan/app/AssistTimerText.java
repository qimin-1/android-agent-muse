package com.linyuan.app;

/**
 * 主助手定时激活服务的日志与通知文案（r597 收口）。
 *
 * <p>与 {@link TaskRunnerText} 同构，但渠道与通知归属不同，单独成类避免两处改动互相牵连。
 */
public final class AssistTimerText {

    private AssistTimerText() {
    }

    public static String wakeFailed() {
        return "申请唤醒锁失败: ";
    }

    public static String foregroundFailed() {
        return "startForeground 失败，直接跑: ";
    }

    public static String runFailed() {
        return "定时激活执行失败: ";
    }

    public static String channelName() {
        return "主助手定时激活";
    }

    public static String channelDescription() {
        return "定时激活主助手期间的临时通知，跑完自动消失";
    }

    public static String notificationTitle() {
        return "正在激活主助手";
    }

    public static String notificationText() {
        return "它正在自己处理这一步，跑完会自动结束";
    }

    public static String noPendingAlarm() {
        return "没有待触发的定时激活，闹钟已撤";
    }

    public static String nextAt(String nowText, int minutes) {
        return "下次定时激活：" + nowText + " 起 " + minutes + " 分钟后";
    }

    public static String scheduleFailed(String message) {
        return "排定时激活失败: " + message;
    }

    public static String receiverFired() {
        return "定时激活到点";
    }

    public static String foregroundFallback(String message) {
        return "起前台服务失败，退回 goAsync: " + message;
    }

    public static String execFailed(String message) {
        return "执行失败: " + message;
    }
}