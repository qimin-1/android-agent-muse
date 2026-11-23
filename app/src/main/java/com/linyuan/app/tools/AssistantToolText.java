package com.linyuan.app.tools;

/**
 * 助手工具的「动作摘要」文案（r543 收口）。
 *
 * <p>工具执行成功或失败后都会往气泡的记忆动作列表里塞一句话；子智能体、档案、记忆三组
 * 各有自己的动词。改字要同步真机气泡显示与测试。
 */
public final class AssistantToolText {

    private AssistantToolText() {
    }

    // ==== 子智能体 ====

    public static String subCreated(String subject) {
        return "新建子智能体 " + subject;
    }

    public static String subCreateFailed(String subject) {
        return "建子智能体失败：" + subject;
    }

    public static String subDeleted(String subject) {
        return "删掉子智能体 " + subject;
    }

    public static String subDeleteFailed(String subject) {
        return "删子智能体失败：" + subject;
    }

    public static String subUpdated(String subject) {
        return "改了子智能体 " + subject;
    }

    public static String subUpdateFailed(String subject) {
        return "改子智能体失败：" + subject;
    }

    public static String subDispatched(String who) {
        return "派给子智能体 " + who;
    }

    public static String subDispatchFailed(String who) {
        return "子智能体 " + who + " 没做成";
    }

    // ==== 档案（perception） ====

    public static String archiveAdded(String title) {
        return "档案 +" + title;
    }

    public static String archiveUpdated(String title) {
        return "改档案：" + title;
    }

    public static String archiveArchived(long id) {
        return "档案移入归档（id " + id + "）";
    }

    public static String archiveRestored(long id) {
        return "从归档恢复（" + id + "）";
    }

    public static String archiveRead(long id) {
        return "查了档案 id " + id;
    }

    public static String archiveTree() {
        return "翻了档案地图";
    }

    public static String archiveList() {
        return "看了归档";
    }

    // ==== 记忆 / 自述 ====

    public static String noteAdded(boolean self, String content) {
        return (self ? "写给自己：" : "记下：") + content;
    }

    public static String noteReplaced(boolean self, String oldText, String content) {
        return (self ? "改写自述：" : "改写：") + oldText + " → " + content;
    }

    public static String noteRemoved(boolean self, String oldText) {
        return (self ? "删除自述：" : "删除：") + oldText;
    }

    public static String memoryListed() {
        return "翻看了自己的记忆";
    }
}