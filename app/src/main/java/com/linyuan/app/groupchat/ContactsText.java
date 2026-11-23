package com.linyuan.app.groupchat;

/**
 * 联系人工具（ContactsHelper）的权限提示与无名兜底（r601 收口）。
 *
 * <p>「No contact named…」等其余英文提示留在调用方。
 */
public final class ContactsText {

    private ContactsText() {
    }

    public static String readPermission() {
        return "No permission to read contacts (设置 → 手机感知 → 联系人权限).";
    }

    public static String writePermission() {
        return "No permission to write contacts (设置 → 手机感知 → 联系人权限).";
    }

    public static String unnamed() {
        return "(无名)";
    }
}