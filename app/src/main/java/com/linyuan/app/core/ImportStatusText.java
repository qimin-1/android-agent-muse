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

    public static String noneSelected() {
        return "未选择文件";
    }

    public static String importing(int count) {
        return "正在导入 " + count + " 个文档…";
    }

    public static String docTruncated(int loaded, int raw) {
        return "已导入 " + loaded + " 字（原件 " + raw + " 字，超出部分未载入）";
    }

    public static String docComplete(int raw) {
        return "已完整导入 " + raw + " 字";
    }

    public static String unnamedDocument() {
        return "未命名文档";
    }

    public static String cannotOpenFile() {
        return "无法打开文件";
    }

    public static String documentLabel() {
        return "文档";
    }

    public static String imageLabel() {
        return "图片";
    }

    public static String photoLabel() {
        return "照片";
    }

    public static String uploadedDocBlock(String doc) {
        return "\n\n【以下是用户上传的文档内容，请按要求回答】\n" + doc;
    }
}