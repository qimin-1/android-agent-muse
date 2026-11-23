package com.linyuan.app.tools;

/**
 * `manage_memory` 的回执与 `read_memory_library` 的只读说明（r579 收口）。
 *
 * <p>增删改三种动作各有校验与成功回执；记忆库只读视图带「谁是这本」的归属标签与一段使用说明。
 */
public final class MemoryToolText {

    private MemoryToolText() {
    }

    public static String contentRequired() {
        return "content 不能为空";
    }

    public static String alreadyExists() {
        return "已存在，未重复添加";
    }

    public static String replaceNeedsFields() {
        return "replace 需要 old_text 与 content";
    }

    public static String noOldTextMatch() {
        return "没有匹配 old_text 的条目";
    }

    public static String oldTextAmbiguous() {
        return "old_text 匹配到多条，请更具体";
    }

    public static String updated() {
        return "已更新";
    }

    public static String removeNeedsOldText() {
        return "remove 需要 old_text";
    }

    public static String removed(int count) {
        return "已删除 " + count + " 条";
    }

    public static String unknownAction() {
        return "未知 action";
    }

    public static String whoSelf() {
        return "主对话自己的笔记";
    }

    public static String whoUser() {
        return "用户";
    }

    public static String readFailed(String message) {
        return "读取记忆库失败：" + message;
    }

    public static String libraryNote() {
        return "这是记忆库（关于用户 + 主对话自己的笔记），只读。你自己那三本在 manage_memory，私人笔记在 self_note。";
    }
}