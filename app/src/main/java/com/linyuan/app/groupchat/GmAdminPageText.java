package com.linyuan.app.groupchat;

/**
 * 群管理员对话页的标题、清空确认、待确认改动、消息流与输入行文案（r552 收口）。
 *
 * <p>提案结果的三种「无事可做」、判重与空名提示、应用成功/失败、暂停与发送都在这里；
 * 待确认条目按序号 + 类型 + 摘要 + 明细拼装，改字只改一处。
 */
public final class GmAdminPageText {

    private GmAdminPageText() {
    }

    public static String pageStep() {
        return "群聊 · 管理员页";
    }

    public static String pageTitle(String roomTitle) {
        return "🧑‍✈️ 群管理员 · " + (roomTitle == null ? "群聊" : roomTitle);
    }

    public static String clearButton() {
        return "🗑 清空对话";
    }

    public static String clearConfirmTitle() {
        return "清空管理员对话";
    }

    public static String clearConfirmBody() {
        return "只清空你和管理员之间的对话记录，不影响群聊讨论内容。确定吗？";
    }

    public static String settingsButton() {
        return "⚙ 管理员设置";
    }

    public static String emptyProposal() {
        return "提案内容为空";
    }

    public static String allDuplicates(int skipped) {
        return "这些角色已经在本群里了（跳过 " + skipped + " 位），没有新增。";
    }

    public static String noAddableMembers() {
        return "没有可添加的角色（提案里的名字都是空的）";
    }

    public static String promptFallbackLog(String name) {
        return "角色「" + name + "」提示词为空（assets 读不到），已回落身份定位";
    }

    public static String noRemovableMembers() {
        return "没有可移除的角色（内置角色不可删除）";
    }

    public static String noMatchingExperts() {
        return "没有匹配到任何专家名字";
    }

    public static String noApplicableChanges() {
        return "没有可应用的改动";
    }

    public static String pendingEntry(int seq, String kindName, String summary, String detail) {
        return seq + ". 【" + kindName + "】" + (summary == null ? "" : summary)
                + "\n  " + detail;
    }

    public static String pendingBanner(int count) {
        return "⚠️ 有 " + count + " 项改动等你确认";
    }

    public static String applyAllButton(int count) {
        return "✔ 全部按此顺序确认（" + count + " 项）";
    }

    public static String rejectButton() {
        return "拒绝";
    }

    public static String allowButton() {
        return "✔ 允许";
    }

    public static String appliedToast() {
        return "已应用";
    }

    public static String applyFailedToast(String err) {
        return "应用失败：" + err;
    }

    public static String emptyChat() {
        return "还没有对话。";
    }

    public static String inputHint() {
        return "跟管理员说点什么…";
    }

    public static String sendButton() {
        return "发送";
    }

    public static String pauseDescription() {
        return "暂停生成";
    }

    public static String pausedToast() {
        return "已暂停生成（已生成的部分会保留）";
    }

    public static String pausingLabel() {
        return "暂停中…";
    }
}