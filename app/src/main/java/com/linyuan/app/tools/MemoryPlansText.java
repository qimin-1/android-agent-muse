package com.linyuan.app.tools;

/**
 * manage_memory / self_note 的回执与预算超限提示（r591 收口）。
 *
 * <p>两条超限提示是 {@link String#format} 的模板，`%d/%d` 依次为已用与预算 token；
 * 「序 / 判 / 事 / 身份 / 笔记」这些分类名是落库数据键，仍留在调用方。
 */
public final class MemoryPlansText {

    private MemoryPlansText() {
    }

    public static String savedTo(String target) {
        return "已保存到「" + target + "」区";
    }

    public static String fullErrorFormat() {
        return "本区记忆已满（%d/%d token），请先用 replace 合并相近条目或 remove 删除不重要的旧条目，再重试本次 add。";
    }

    public static String selfFullErrorFormat() {
        return "你自己的笔记写满了（%d/%d token）。用 replace 合并、或 remove 删掉你不再需要的，再重试。";
    }

    public static String selfSaved(String category) {
        return "已写入你自己的笔记（" + category + "）";
    }
}