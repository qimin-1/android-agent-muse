package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r603：锁定记忆整理的三条响应校验错误。 */
public class MemoryConsolidationTextTest {

    @Test
    public void responseErrorsAreExact() {
        assertEquals("模型没有返回内容", MemoryConsolidationText.emptyResponse());
        assertEquals("模型返回结构异常", MemoryConsolidationText.badStructure());
        assertEquals("模型返回的不是 JSON", MemoryConsolidationText.notJson());
    }

    @Test
    public void errorsAreDistinct() {
        assertTrue(!MemoryConsolidationText.emptyResponse()
                .equals(MemoryConsolidationText.notJson()));
    }
}