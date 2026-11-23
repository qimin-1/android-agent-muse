package com.linyuan.app.tools;

/**
 * file_manager 工具的结果文案（r536 收口）。
 *
 * <p>目录列表、读/写/删/建文件夹的固定文本与 JSON 里的类型值都在这里；
 * 路径与条目内容是变量，由调用方拼进来，改字必须同步改测试。
 */
public final class FileManagerToolText {

    private FileManagerToolText() {
    }

    public static String needsAllFilesAccess() {
        return "需要所有文件访问权限。请在系统设置里开启：设置-应用-lin渊-权限-所有文件访问"
                + "（或直接对我说：打开文件权限，我会帮你跳过去）。未开启只能访问应用私有目录。";
    }

    public static String unknownAction() {
        return "未知文件操作";
    }

    public static String operationFailed(String reason) {
        return "文件操作失败：" + reason;
    }

    // ==== 列目录 ====

    public static String notDirectory(String path) {
        return "路径不存在或不是文件夹：" + path;
    }

    public static String typeDir() {
        return "文件夹";
    }

    public static String typeFile() {
        return "文件";
    }

    public static String dirListing(String path, int count, String json) {
        return "文件夹 " + path + " 内容（" + count + " 项）：\n" + json;
    }

    // ==== 读文件 ====

    public static String fileMissing(String path) {
        return "文件不存在：" + path;
    }

    public static String fileTooLarge(String sizeText) {
        return "文件太大（>" + sizeText + "），只读前一部分";
    }

    public static String unreadable(String path) {
        return "无法读取（可能是二进制/超大文件）：" + path;
    }

    public static String fileContent(String path, String content) {
        return "文件 " + path + " 内容：\n" + content;
    }

    // ==== 写文件 ====

    public static String writeNeedsPath() {
        return "write_file 需要 new_path 参数";
    }

    public static String written(String path, int chars) {
        return "已写入 " + path + "（" + chars + " 字符）";
    }

    // ==== 删除 / 新建 ====

    public static String pathMissing(String path) {
        return "路径不存在：" + path;
    }

    public static String deleted(String path) {
        return "已删除 " + path;
    }

    public static String deleteFailed(String path) {
        return "删除失败（可能权限不足）：" + path;
    }

    public static String dirCreated(String path) {
        return "已新建文件夹 " + path;
    }

    public static String dirCreateFailed(String path) {
        return "新建文件夹失败（可能已存在或权限不足）：" + path;
    }
}