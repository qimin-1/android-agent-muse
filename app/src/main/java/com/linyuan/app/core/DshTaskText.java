package com.linyuan.app.core;

/** 发送电脑任务（dsh）时的前置检查与投递结果文案。 */
public final class DshTaskText {

    private DshTaskText() { }

    public static String notPaired() {
        return "手机还没连接电脑。请让用户在输入框「＋」→「连电脑」里扫码配对后再试。";
    }

    public static String disabled() {
        return "手机上的电脑连接已关闭。请用户在「＋」→「连电脑」里重新连接。";
    }

    public static String emptyTask() {
        return "任务内容是空的，没有发送。";
    }

    public static String noConversation() {
        return "当前没有有效对话，无法绑定电脑会话。";
    }

    public static String disconnected(String stateLabel) {
        return "电脑端当前未连接（" + stateLabel + "）。已经让它在后台重连，请稍后再发一次。";
    }

    public static String droppedLocally() {
        return "连接在发送瞬间断开，任务没有送到电脑";
    }

    public static String droppedReply() {
        return "任务没有发出去：连接刚好断了。任务卡显示为失败，可以点「重发」。";
    }

    public static String delivered(String requestId) {
        return "已投递到电脑（任务卡已插入当前对话，request_id=" + requestId + "）。"
                + "电脑端会异步执行，完成后会自动通知用户；不要在回复里编造执行结果。"
                + "用户问进度或结果时，用 action=task_status 读取。";
    }

    /** 重发返回的文案是否表示「已投递」；卡片据此把长文案换成「已重新发送」。 */
    public static boolean deliveredOk(String reply) {
        return reply != null && reply.startsWith("已投递");
    }

    public static String rpcDisconnected() {
        return "电脑连接断了";
    }

    public static String rpcMainThread() {
        return "电脑 RPC 不能在主线程同步调用";
    }

    public static String rpcTimeout() {
        return "电脑端没有响应（超时）";
    }

    public static String rpcFailed() {
        return "电脑端返回失败";
    }
}