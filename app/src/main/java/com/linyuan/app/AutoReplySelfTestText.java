package com.linyuan.app;

/**
 * 自动回复自检的日志与失败文案（r595 收口）：debug 限定、横幅、权限行、
 * 锁名、被占用跳过、服务已启动、两条启动失败。
 */
public final class AutoReplySelfTestText {

    private AutoReplySelfTestText() {
    }

    public static String debugOnlyIgnored() {
        return "自动回复自检只在 debug 构建可用，已忽略";
    }

    public static String banner() {
        return "===== 自动回复链路自检（绕过时段/主对话/总开关）=====";
    }

    public static String permissionLine(boolean accessibility, boolean notification) {
        return "无障碍=" + accessibility + "  通知使用权=" + notification;
    }

    public static String lockName() {
        return "自检";
    }

    public static String skippedBusy() {
        return "已有 AI 在跑（或锁被占），本次自检跳过 —— 不复用不抢占";
    }

    public static String serviceStarted() {
        return "已启动 AutoReplyService，接着看 VC_AUTOREPLY / VC_AGENT 日志";
    }

    public static String startFailed() {
        return "自检启动失败：";
    }

    public static String launchFailed() {
        return "启动失败: ";
    }
}