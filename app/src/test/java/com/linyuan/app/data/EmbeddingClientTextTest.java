package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r603：锁定向量接口客户端的三条错误提示。 */
public class EmbeddingClientTextTest {

    @Test
    public void keyError() {
        assertEquals("没有配置 API Key，无法生成向量", EmbeddingClientText.noApiKey());
    }

    @Test
    public void responseErrors() {
        assertEquals("Embedding 接口没有返回 data", EmbeddingClientText.noData());
        assertEquals("Embedding 接口没有返回 embedding 向量", EmbeddingClientText.noEmbedding());
    }
}