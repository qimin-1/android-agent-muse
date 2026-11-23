package com.linyuan.app.ui;

/**
 * 输入区附件槽（AttachmentSlots）的提示文案（r605 收口）。
 */
public final class AttachmentSlotsText {

    private AttachmentSlotsText() {
    }

    public static String maxAttachments(int max) {
        return "最多同时带 " + max + " 个附件";
    }
}