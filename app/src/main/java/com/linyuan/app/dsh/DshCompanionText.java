package com.linyuan.app.dsh;

/**
 * 电脑连接前台服务的通知标题与三条失败提示（r589 收口）。
 *
 * <p>标题统一以「lin渊 · 」开头，状态机每个分支只换后半句。
 */
public final class DshCompanionText {

    private DshCompanionText() {
    }

    public static String channelTitle() {
        return "lin渊 · 电脑连接";
    }

    public static String preparing() {
        return "准备连接…";
    }

    public static String foregroundFailed(String message) {
        return "startForeground 失败: " + message;
    }

    public static String approvalNotSent() {
        return "审批没发出去：电脑连接已断开";
    }

    public static String cancelFailed() {
        return "取消失败：任务还没到电脑端或连接已断开";
    }

    public static String titleConnected() {
        return "lin渊 · 电脑已连接";
    }

    public static String titleConnecting() {
        return "lin渊 · 正在连接电脑";
    }

    public static String titleReconnecting() {
        return "lin渊 · 电脑已断开，重连中";
    }

    public static String titleRevoked() {
        return "lin渊 · 配对已失效";
    }

    public static String titleNoPair() {
        return "lin渊 · 还没有配对电脑";
    }

    public static String titleClosed() {
        return "lin渊 · 电脑连接已关闭";
    }

    public static String titleDefault() {
        return "lin渊 · 电脑连接";
    }
}