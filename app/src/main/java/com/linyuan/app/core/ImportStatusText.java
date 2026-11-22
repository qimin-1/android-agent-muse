package com.linyuan.app.core;

/** 图片/文档导入过程的用户提示。 */
public final class ImportStatusText {

    private ImportStatusText() { }

    public static String reading(String label) {
        return "正在读取" + label + "…";
    }

    public static String readFailed(String label) {
        return label + "读取失败";
    }

    public static String addedToInput(String label) {
        return label + "已加入输入框，点发送让群里 AI 讨论";
    }

    public static String imported(String label) {
        return "已导入" + label;
    }

    public static String addedPending(String label) {
        return label + "已加入待发送";
    }

    public static String saveFailed(String label) {
        return label + "保存失败";
    }

    public static String docReadFailed(String message) {
        return "读取文档失败：" + message;
    }

    public static String docPickFailed(String message) {
        return "选择文档失败：" + message;
    }
}