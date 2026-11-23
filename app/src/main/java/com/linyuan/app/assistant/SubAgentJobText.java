package com.linyuan.app.assistant;

/**
 * Job lifecycle copy for the sub-agent runner (r528).
 *
 * <p>Covers the visible job states, the "what is running" report, dispatch
 * receipts and the report-back note written into the assistant conversation.
 */
public final class SubAgentJobText {

    private SubAgentJobText() { }

    public static String running() {
        return "运行中";
    }

    public static String waiting() {
        return "等时间到";
    }

    public static String stopped() {
        return "已叫停";
    }

    public static String failed() {
        return "失败";
    }

    public static String done() {
        return "跑完了";
    }

    public static String jobsNone() {
        return "现在没有子智能体在跑。";
    }

    public static String jobsHeader() {
        return "正在跑的活儿：\n";
    }

    public static String jobHead(String name, String id) {
        return "· " + name + "（job " + id;
    }

    public static String jobDue(long leftMinutes, String state) {
        return "，还没开始，约 " + leftMinutes + " 分钟后开始，" + state;
    }

    public static String jobElapsed(long seconds, String state) {
        return "，已跑 " + seconds + " 秒，" + state;
    }

    public static String jobTaskTail(String briefTask) {
        return "）\n  任务：" + briefTask + "\n";
    }

    public static String error(String message) {
        return "执行出错：" + message;
    }

    public static String afterJobFailed(String message) {
        return "回报后续处理失败: " + message;
    }

    public static String stopLog(String id, String name) {
        return "叫停 " + id + "（" + name + "）";
    }

    public static String dispatchDueNote(int minutes) {
        return "已经排好了，它会在约 " + minutes + " 分钟后**自己开始**，"
                + "现在不会碰手机（不用等它、也别替它写结果）。"
                + "把这一步告诉用户：到点谁去做什么；它跑完会自己带着结果回来叫醒你。";
    }

    public static String dispatchNowNote() {
        return "已经派出去了，它在后台跑（不用等它、也别替它写结果）。"
                + "把这一步告诉用户：派给了谁、让它做什么，然后正常收尾；"
                + "它跑完会自己带着结果回来叫醒你，那时你再决定汇报还是接着派。";
    }

    public static String emptyResult(String state) {
        return "（它没交出内容，状态：" + state + "）";
    }

    public static String reportNote(String name, String body, String id, long seconds, String state) {
        return "🧩 【子智能体回报】" + name + "：\n" + body
                + "\n\n（job " + id + "，用时 " + seconds + " 秒，状态 " + state + "）";
    }

    public static String stoppedNoWake(String id) {
        return "活儿 " + id + " 是叫停的，不唤醒主助手";
    }

    public static String hostUnavailable() {
        return "回报已写进会话，但主助手起不来，没跑后续那一轮";
    }

    public static String promptTag() {
        return "[子智能体回报]";
    }

    public static String followupTurn(int length) {
        return "回报后主助手又跑了一轮：" + length + " 字";
    }
}