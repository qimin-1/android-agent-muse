package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r601：锁定群资料库的日志与额度拒绝提示。 */
public class GmPoolStoreTextTest {

    @Test
    public void memoryFailures() {
        assertEquals("getGmAgentMemory 失败: boom",
                GmPoolStoreText.agentMemoryGetFailed("boom"));
        assertEquals("setGmAgentMemory 失败: boom",
                GmPoolStoreText.agentMemorySetFailed("boom"));
    }

    @Test
    public void overQuotaCarriesBothNumbers() {
        assertEquals("压缩结论超资料额度被拒：900 > 800",
                GmPoolStoreText.overQuota(900, 800));
    }

    @Test
    public void poolFailures() {
        assertEquals("insertGmPoolItem 失败: boom", GmPoolStoreText.insertFailed("boom"));
        assertEquals("searchGmPool 失败: boom", GmPoolStoreText.searchFailed("boom"));
        assertEquals("fetchGmPoolContent 失败: boom",
                GmPoolStoreText.fetchContentFailed("boom"));
    }

    @Test
    public void quotaLineDiffersFromLogs() {
        assertTrue(!GmPoolStoreText.overQuota(1, 2)
                .equals(GmPoolStoreText.insertFailed("1 > 2")));
    }
}