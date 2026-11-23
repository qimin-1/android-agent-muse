package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定群聊房间的孤儿清理日志。 */
public class GmRoomStoreTextTest {

    @Test
    public void cleanupDoneCarriesBothCounts() {
        assertEquals("cleanupOrphanGmData: 清理孤儿房间 2 个，共删除 9 行",
                GmRoomStoreText.cleanupDone(2, 9));
    }

    @Test
    public void cleanupFailureCarriesCause() {
        assertEquals("cleanupOrphanGmData 失败: boom", GmRoomStoreText.cleanupFailed("boom"));
    }
}