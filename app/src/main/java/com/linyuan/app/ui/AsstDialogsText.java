package com.linyuan.app.ui;

/**
 * 三个助手弹窗的文案（r584 收口）：编辑重发、编辑备注、角色提示词。
 *
 * <p>「取消 / 保存」仍走 {@link com.linyuan.app.core.CommonLabels}；
 * 这里只放弹窗自己的标题、警告、占位与提示。
 */
public final class AsstDialogsText {

    private AsstDialogsText() {
    }

    public static String editResendTitle() {
        return "✏️ 编辑并重新发送";
    }

    public static String resendWarning() {
        return "重发后，这条消息和它之后的回复会被删除。";
    }

    public static String editResendWarn(boolean hadAttachment) {
        return "重发后，这条消息和它之后的 AI 回复会被删除。"
                + (hadAttachment ? "\n注意：原消息里的图片/文档附件不会随重发带过去，只保留文字。" : "");
    }

    public static String resendButton() {
        return "重新发送";
    }

    public static String emptyContent() {
        return "内容不能为空";
    }

    public static String busyThinking() {
        return "助手正在思考…";
    }

    public static String editNoteTitle() {
        return "✏️ 编辑备注";
    }

    public static String noteHint() {
        return "比如：买手机那次";
    }

    public static String rolePromptTitle(String agentName) {
        return "🎭 角色提示词 · " + agentName;
    }

    public static String rolePromptTip(String agentName) {
        return "只对" + agentName + "生效，不影响主对话。";
    }

    public static String rolePromptHint() {
        return "比如：你是一个耐心的健身教练，说话直接，每次都追问进度";
    }

    public static String restoreDefault() {
        return "恢复默认";
    }

    public static String restoredDefaultToast() {
        return "已填回默认，点「保存」生效";
    }
}