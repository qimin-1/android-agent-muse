package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定群聊自定义模板建表的失败日志。 */
public class GmTemplateStoreTextTest {

    @Test
    public void ensureTableFailureCarriesCause() {
        assertEquals("ensureCustomTemplateTable 失败: boom",
                GmTemplateStoreText.ensureTableFailed("boom"));
    }
}