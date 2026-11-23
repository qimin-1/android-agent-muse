package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r599：锁定内置子智能体的档位兜底与配置读写日志。 */
public class SubAgentStoreTextTest {

    @Test
    public void levelFallbackCarriesNumber() {
        assertEquals("档位 3", SubAgentStoreText.levelFallback(3));
    }

    @Test
    public void readAndWriteFailures() {
        assertEquals("子智能体配置读不出来，当成还没有: boom",
                SubAgentStoreText.configReadFailed("boom"));
        assertEquals("子智能体配置写不进去: boom",
                SubAgentStoreText.configWriteFailed("boom"));
    }

    @Test
    public void builtinFailures() {
        assertEquals("内置子智能体失败: boom", SubAgentStoreText.builtinFailed("boom"));
    }

    @Test
    public void promptSyncAndCreation() {
        assertEquals("屏幕操作员提示词已同步到 v4", SubAgentStoreText.promptSynced(4));
        assertEquals("已内置固定子智能体：屏幕操作员",
                SubAgentStoreText.builtinCreated("屏幕操作员"));
    }
}