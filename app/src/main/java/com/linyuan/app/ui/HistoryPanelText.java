package com.linyuan.app.ui;

/**
 * 「历史对话」弹窗的文案（r571 收口）：空态、条目标题、失败/记忆徽章、备注与删除流程。
 *
 * <p>标题里「（当前）」只在当前会话出现，分隔符两个空格 + 中点 + 两个空格；
 * 删除确认与回执都带序号，改字只改一处。
 */
public final class HistoryPanelText {

    private HistoryPanelText() {
    }

    public static String empty() {
        return "暂无历史对话";
    }

    public static String head(int no, boolean current, int count) {
        return "对话" + no + (current ? "（当前）" : "") + "  ·  " + count + " 条";
    }

    public static String failBadge(int failCount) {
        return "失败 " + failCount;
    }

    public static String memoryBadge() {
        return "记忆";
    }

    public static String noteButton() {
        return "备注";
    }

    public static String previewFallback() {
        return "（图片/文档消息）";
    }

    public static String deleteTitle(int no) {
        return "删除对话" + no;
    }

    public static String deleteBody() {
        return "将永久删除这段对话的所有消息和语音，无法恢复。";
    }

    public static String deletedToast(int no) {
        return "已删除对话" + no;
    }

    public static String noteClearedToast() {
        return "已清除备注";
    }

    public static String noteSavedToast() {
        return "备注已保存";
    }

    public static String noteTitle() {
        return "✏️ 编辑备注";
    }

    public static String noteSubtitle(int no) {
        return "给「对话" + no + "」打个标签";
    }

    public static String noteHint() {
        return "如：周末计划 / 软考复习安排";
    }
}