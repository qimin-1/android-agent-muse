package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r601：锁定感知树仓库的五条读写日志。 */
public class PerceptionTreeStoreTextTest {

    @Test
    public void liveTreeFailures() {
        assertEquals("写感知树节点失败: boom", PerceptionTreeStoreText.nodeWriteFailed("boom"));
        assertEquals("读感知树失败: boom", PerceptionTreeStoreText.readFailed("boom"));
        assertEquals("改感知树失败: boom", PerceptionTreeStoreText.updateFailed("boom"));
    }

    @Test
    public void archiveFailures() {
        assertEquals("写感知树归档失败: boom",
                PerceptionTreeStoreText.archiveWriteFailed("boom"));
        assertEquals("读感知树归档失败: boom",
                PerceptionTreeStoreText.archiveReadFailed("boom"));
    }
}