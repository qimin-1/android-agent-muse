package com.linyuan.app.dsh;

/**
 * 审批页的标题、操作名、参数区标题、底部说明、倒计时与三条提示（r581 收口）。
 *
 * <p>两个按钮文字与「已允许/已拒绝」分别复用 {@link DshNotifierText} 与
 * {@link DshControlText}，避免同一句话在三处各写一遍。
 */
public final class DshApprovalText {

    private DshApprovalText() {
    }

    public static String title() {
        return "🛡 电脑端请求审批";
    }

    public static String toolLine(String name) {
        return "操作：" + name;
    }

    public static String unknownTool() {
        return "未知";
    }

    public static String argsTitle() {
        return "具体参数（电脑端将执行的内容）";
    }

    public static String note() {
        return "只允许这一次；任务结束后权限自动收回。手机不在线时，电脑端会一直等到超时。";
    }

    public static String expired() {
        return "审批已超时；可以回到对话查看任务状态。";
    }

    public static String countdown(long seconds) {
        return "剩余 " + (seconds / 60) + " 分 " + (seconds % 60) + " 秒（超时视为拒绝）";
    }

    public static String disconnectedToast() {
        return "电脑连接已断开，暂时发不出审批结果";
    }

    public static String sendFailedToast() {
        return "发送失败，请重试";
    }
}