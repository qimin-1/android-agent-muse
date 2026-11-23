package com.linyuan.app.data;

/**
 * 向量接口客户端（EmbeddingClient）的三条错误提示（r603 收口）。
 */
public final class EmbeddingClientText {

    private EmbeddingClientText() {
    }

    public static String noApiKey() {
        return "没有配置 API Key，无法生成向量";
    }

    public static String noData() {
        return "Embedding 接口没有返回 data";
    }

    public static String noEmbedding() {
        return "Embedding 接口没有返回 embedding 向量";
    }
}