package com.linyuan.app.core;

/**
 * 文档抽取的拒收与失败文案（r594 收口）：空文件、超 5MB、读取失败、二进制、
 * 扫描件 PDF、解码失败、乱码占比过高。
 */
public final class DocExtractorText {

    private DocExtractorText() {
    }

    public static String fileEmpty() {
        return "文件为空";
    }

    public static String tooLarge() {
        return "文件超过 5MB 上限，未导入";
    }

    public static String readFailed() {
        return "读取失败：";
    }

    public static String binaryNotText() {
        return "这是图片/音视频等二进制文件，不能当文本文档导入。"
                + "图片请在对话里点 📷 发送，我才能看到它并识别内容。";
    }

    public static String scannedPdf() {
        return "PDF 无法提取文字（可能是扫描件/图片型 PDF）";
    }

    public static String decodeFailed() {
        return "未能解码为文本（UTF-8/GBK 均失败）";
    }

    public static String garbledTooMuch(long percent) {
        return "这个文件不是文本（" + percent
                + "% 的内容无法解码），不能导入。图片请用对话里的 📷 发送。";
    }
}