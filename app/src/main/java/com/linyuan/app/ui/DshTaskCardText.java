package com.linyuan.app.ui;

/**
 * 主对话里「电脑任务」卡片的文案（r584 收口）：标题兜底、三态占位、会话行与四个按钮。
 *
 * <p>卡片头「💻 电脑任务」与详情弹窗共用 {@code DshControlText.taskDetailTitle(null)}；
 * 「已投递」前缀由 {@code DshTaskText.deliveredOk} 判定，不在卡片里另写一份。
 */
public final class DshTaskCardText {

    private DshTaskCardText() {
    }

    public static String missingInfo() {
        return "任务信息缺失";
    }

    public static String untitled() {
        return "未命名任务";
    }

    public static String handingOver() {
        return "正在交给电脑…";
    }

    public static String runningOnPc() {
        return "电脑正在执行…";
    }

    public static String sessionPrefix() {
        return "电脑会话 ";
    }

    public static String cancel() {
        return "取消任务";
    }

    public static String cancelSent() {
        return "已发送取消";
    }

    public static String cancelFailed() {
        return "取消失败：连接已断开或任务还没到电脑";
    }

    public static String detail() {
        return "任务详情";
    }

    public static String resend() {
        return "重发";
    }

    public static String resent() {
        return "已重新发送";
    }
}