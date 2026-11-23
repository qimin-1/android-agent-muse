package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r603：锁定知识库仓库的两条读写日志。 */
public class KnowledgeStoreTextTest {

    @Test
    public void backfillFailureCarriesCause() {
        assertEquals("回填文档发送时间失败: boom", KnowledgeStoreText.backfillSentAtFailed("boom"));
    }

    @Test
    public void listFailureCarriesCause() {
        assertEquals("列知识库文档失败: boom", KnowledgeStoreText.listFailed("boom"));
    }
}