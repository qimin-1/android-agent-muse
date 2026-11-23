package com.linyuan.app.data;

/**
 * 长期记忆仓库（MemoryStore）的两条读写日志（r599 收口）。
 *
 * <p>分类键（其他/画像/工作/经验/自述…）与 SQL 属于持久化数据，留在 {@link MemoryStore}。
 */
public final class MemoryStoreText {

    private MemoryStoreText() {
    }

    public static String embeddingListFailed(String message) {
        return "listMemoriesWithoutEmbedding 失败: " + message;
    }

    public static String restoreArchivedFailed(String message) {
        return "恢复误归档失败: " + message;
    }
}