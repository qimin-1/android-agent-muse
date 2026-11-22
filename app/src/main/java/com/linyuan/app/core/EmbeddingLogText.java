package com.linyuan.app.core;

/** 向量写入与检索退化时的诊断文案。 */
public final class EmbeddingLogText {

    private EmbeddingLogText() { }

    public static String chunkVectorFailed(String message) {
        return "知识库分片算向量失败（该片将无向量，仅关键词可搜）: " + message;
    }

    public static String memoryQueryVectorFailed(String message) {
        return "记忆检索查询向量失败（本轮退化为纯关键词排序）: " + message;
    }

    public static String knowledgeQueryVectorFailed(String message) {
        return "知识库检索查询向量失败（本轮退化为纯关键词命中）: " + message;
    }
}