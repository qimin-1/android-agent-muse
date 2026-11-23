package com.linyuan.app.data;

/**
 * 群聊文档库的读失败日志（r597 收口）：建表、分组列表、单房间列表、单篇、分块读取、预览。
 *
 * <p>建表 SQL 里「（已删除的群）」是 SQL 兜底值，属数据不抽。
 */
public final class GmDocStoreText {

    private GmDocStoreText() {
    }

    public static String ensureTableFailed() {
        return "ensureGmDocsTable 失败: ";
    }

    public static String listAllFailed() {
        return "listAllGmDocsGrouped 失败: ";
    }

    public static String listFailed() {
        return "listGmDocs 失败: ";
    }

    public static String getFailed() {
        return "getGmDoc 失败: ";
    }

    public static String contentChunkFailed() {
        return "getGmDocContent 分块读取失败 off=";
    }

    public static String previewFailed() {
        return "getGmDocPreview 失败: ";
    }
}