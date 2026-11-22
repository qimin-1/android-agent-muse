package com.linyuan.app.core;

/** 历史对话记忆扫描的状态与提示文案。 */
public final class MemoryScanText {

    private MemoryScanText() { }

    public static String emptyStatus() {
        return "没有待整理的对话（全部都已处理）";
    }

    public static String emptyToast() {
        return "没有待整理的对话";
    }

    public static String startStatus(int count) {
        return "开始扫描 " + count + " 个对话（按顺序逐个处理）…";
    }

    public static String startToast(int count) {
        return "已开始扫描 " + count + " 个对话，按顺序来，请稍等";
    }

    public static String doneStatus(boolean hasError) {
        return hasError ? "扫描完成，但有条目失败（原因见下）" : "扫描完成（全部已整理）";
    }

    public static String doneToast(boolean hasError) {
        return hasError
                ? "扫描完成，但有整理失败——原因已显示在按钮下面"
                : "历史对话扫描完成";
    }

    public static String lastError(String when, String err) {
        return "上次整理失败（" + when + "）：" + err
                + "\n—— 修好上面的「记忆整理模型」后，点上面的按钮重新扫描。";
    }

    public static String storeBanner(int added, int updated) {
        return updated > 0
                ? "已记住 " + added + " 条、更新 " + updated + " 条"
                : "已记住 " + added + " 条";
    }
}