package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r601：锁定用户文档库的六条日志。 */
public class UserDocStoreTextTest {

    @Test
    public void queryFailures() {
        assertEquals("getUserDoc 失败: boom", UserDocStoreText.getFailed("boom"));
        assertEquals("listUserDocs 失败: boom", UserDocStoreText.listFailed("boom"));
        assertEquals("findUserDocsByTitle 失败: boom",
                UserDocStoreText.findByTitleFailed("boom"));
    }

    @Test
    public void chunkFailureCarriesOffset() {
        assertEquals("getUserDocContent 分块读取失败 off=42: boom",
                UserDocStoreText.contentChunkFailed(42, "boom"));
    }

    @Test
    public void writeFailures() {
        assertEquals("deleteUserDoc 失败: boom", UserDocStoreText.deleteFailed("boom"));
        assertEquals("updateUserDoc 失败: boom", UserDocStoreText.updateFailed("boom"));
    }

    @Test
    public void allCarryCause() {
        assertTrue(UserDocStoreText.getFailed("x").endsWith("x"));
        assertTrue(UserDocStoreText.contentChunkFailed(1, "x").endsWith("x"));
    }
}