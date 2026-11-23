package com.linyuan.app.data;

/**
 * 知识库仓库（KnowledgeStore）的两条读写日志（r603 收口）。
 *
 * <p>「未命名文档」复用 {@link com.linyuan.app.core.ImportStatusText#unnamedDocument()}。
 */
public final class KnowledgeStoreText {

    private KnowledgeStoreText() {
    }

    public static String backfillSentAtFailed(String message) {
        return "回填文档发送时间失败: " + message;
    }

    public static String listFailed(String message) {
        return "列知识库文档失败: " + message;
    }
}