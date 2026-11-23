package com.linyuan.app.tools;

/**
 * 定时任务工具（create_task / list_tasks / manage_task）的回复与错误文案（r559 收口）。
 *
 * <p>上限、创建/取消/暂停/恢复四条成功消息、四种失败、一次性任务的「不再执行」、
 * 每天/每周的排程描述都在这里；改字只改一处。
 */
public final class TaskToolText {

    private TaskToolText() {
    }

    public static String unknownTool() {
        return "未知任务工具";
    }

    public static String promptRequired() {
        return "prompt 不能为空（到点要执行什么）";
    }

    public static String activeLimit(int max) {
        return "活动定时任务已达上限 " + max + " 个。请先取消一些不用的任务（用 list_tasks 查看）。";
    }

    public static String created(String title, String when) {
        return "已创建定时任务「" + title + "」，执行时间：" + when;
    }

    public static String neverAgain() {
        return "（不再执行）";
    }

    public static String taskNotFound(long id) {
        return "没有找到 id=" + id + " 的任务，请先用 list_tasks 查看";
    }

    public static String cancelled(String title) {
        return "已取消并删除任务「" + title + "」";
    }

    public static String paused(String title) {
        return "已暂停任务「" + title + "」";
    }

    public static String resumed(String title) {
        return "已恢复任务「" + title + "」";
    }

    public static String unknownAction(String action) {
        return "未知 action：" + action;
    }

    public static String daily(String hm) {
        return "每天 " + hm;
    }

    /** 1 到 7 分别对应周一到周日；越界按边界取值，保证调用方不会数组越界。 */
    public static String weekday(int dow) {
        String[] names = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        int idx = Math.max(1, Math.min(7, dow)) - 1;
        return names[idx];
    }
}