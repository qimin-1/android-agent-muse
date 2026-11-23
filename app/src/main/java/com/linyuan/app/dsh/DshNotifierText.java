package com.linyuan.app.dsh;

/**
 * 电脑端通知的渠道名、任务标题、审批按钮与两条失败日志（r577 收口）。
 *
 * <p>渠道名与说明给系统设置页看；任务标题按完成/取消/失败三态；审批标题与按钮
 * 直接出现在通知栏，改字只改一处。
 */
public final class DshNotifierText {

    private DshNotifierText() {
    }

    public static String connectionChannel() {
        return "电脑连接（常驻）";
    }

    public static String connectionChannelDesc() {
        return "手机与笔记本 dsh 智能体保持连接；断开期间会显示重连状态";
    }

    public static String taskChannel() {
        return "电脑任务结果";
    }

    public static String taskChannelDesc() {
        return "电脑端任务完成、失败或被取消时提醒";
    }

    public static String approvalChannel() {
        return "电脑端审批请求";
    }

    public static String approvalChannelDesc() {
        return "电脑端要执行有风险的操作时，在这里允许或拒绝（30 分钟内有效）";
    }

    public static String taskDone() {
        return "✅ 电脑任务完成";
    }

    public static String taskCancelled() {
        return "⏹ 电脑任务已取消";
    }

    public static String taskFailed() {
        return "⚠️ 电脑任务失败";
    }

    public static String taskNotifyFailLog(String message) {
        return "任务通知失败: " + message;
    }

    public static String unknownAction() {
        return "未知操作";
    }

    public static String toolLine(String tool) {
        return "工具：" + tool;
    }

    public static String approvalTitle(String tool) {
        return "🛡 电脑端请求审批 · " + tool;
    }

    public static String allowOnce() {
        return "✅ 允许一次";
    }

    public static String deny() {
        return "⛔ 拒绝";
    }

    public static String approvalNotifyFailLog(String message) {
        return "审批通知失败: " + message;
    }
}