package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r599：锁定长期记忆仓库的两条读写日志。 */
public class MemoryStoreTextTest {

    @Test
    public void embeddingListFailure() {
        assertEquals("listMemoriesWithoutEmbedding 失败: boom",
                MemoryStoreText.embeddingListFailed("boom"));
    }

    @Test
    public void restoreArchivedFailure() {
        assertEquals("恢复误归档失败: boom", MemoryStoreText.restoreArchivedFailed("boom"));
    }

    @Test
    public void bothCarryCauseAndDiffer() {
        String a = MemoryStoreText.embeddingListFailed("x");
        String b = MemoryStoreText.restoreArchivedFailed("x");
        assertTrue(a.endsWith("x") && b.endsWith("x"));
        assertTrue(!a.equals(b));
    }
}