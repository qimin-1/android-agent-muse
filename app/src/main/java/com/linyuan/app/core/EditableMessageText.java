package com.linyuan.app.core;

/** 「编辑并重新发送」时，从原始消息内容里剥掉附件与元数据标记，只留可编辑的正文。 */
public final class EditableMessageText {

    private static final String[] MARKERS = {
            "@@IMG:", "@@DOC:", "@@DUR:", "@@THINKING:", "@@MEMUSE:", "@@TOOLS:"
    };

    /** 可编辑正文（已 trim）。 */
    public final String text;
    /** 原文里是否含有会被丢弃的附件/标记。 */
    public final boolean hadAttachment;

    private EditableMessageText(String text, boolean hadAttachment) {
        this.text = text;
        this.hadAttachment = hadAttachment;
    }

    public static EditableMessageText of(String raw) {
        String content = raw == null ? "" : raw;
        int cut = content.length();
        for (String marker : MARKERS) {
            int i = content.indexOf(marker);
            if (i >= 0 && i < cut) cut = i;
        }
        return new EditableMessageText(content.substring(0, cut).trim(), cut < content.length());
    }
}
