package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 向量退化诊断文案的行为测试。 */
public class EmbeddingLogTextTest {

    @Test
    public void chunkVectorFailedKeepsMessage() {
        assertEquals("知识库分片算向量失败（该片将无向量，仅关键词可搜）: boom",
                EmbeddingLogText.chunkVectorFailed("boom"));
    }

    @Test
    public void chunkVectorFailedKeepsNullAsText() {
        assertEquals("知识库分片算向量失败（该片将无向量，仅关键词可搜）: null",
                EmbeddingLogText.chunkVectorFailed(null));
    }

    @Test
    public void memoryQueryVectorFailedKeepsMessage() {
        assertEquals("记忆检索查询向量失败（本轮退化为纯关键词排序）: boom",
                EmbeddingLogText.memoryQueryVectorFailed("boom"));
    }

    @Test
    public void memoryQueryVectorFailedKeepsNullAsText() {
        assertEquals("记忆检索查询向量失败（本轮退化为纯关键词排序）: null",
                EmbeddingLogText.memoryQueryVectorFailed(null));
    }

    @Test
    public void knowledgeQueryVectorFailedKeepsMessage() {
        assertEquals("知识库检索查询向量失败（本轮退化为纯关键词命中）: boom",
                EmbeddingLogText.knowledgeQueryVectorFailed("boom"));
    }

    @Test
    public void knowledgeQueryVectorFailedKeepsNullAsText() {
        assertEquals("知识库检索查询向量失败（本轮退化为纯关键词命中）: null",
                EmbeddingLogText.knowledgeQueryVectorFailed(null));
    }
}