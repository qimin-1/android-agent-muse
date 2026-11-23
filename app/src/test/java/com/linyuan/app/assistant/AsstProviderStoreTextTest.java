package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r604：锁定子智能体服务商仓库的两条读写日志与模型数后缀。 */
public class AsstProviderStoreTextTest {

    @Test
    public void storeLogsCarryCause() {
        assertEquals("子智能体服务商读不出来，当成还没有: boom",
                AsstProviderStoreText.readFailed("boom"));
        assertEquals("子智能体服务商写不进去: boom",
                AsstProviderStoreText.writeFailed("boom"));
    }

    @Test
    public void modelCountSuffixKeepsParentheses() {
        assertEquals("（3 个模型）", AsstProviderStoreText.modelCountSuffix(3));
    }
}