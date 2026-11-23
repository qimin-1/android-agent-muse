package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r597：锁定群聊文档库的六条读失败日志。 */
public class GmDocStoreTextTest {

    @Test
    public void tableAndListLogs() {
        assertEquals("ensureGmDocsTable 失败: boom", GmDocStoreText.ensureTableFailed() + "boom");
        assertEquals("listAllGmDocsGrouped 失败: boom", GmDocStoreText.listAllFailed() + "boom");
        assertEquals("listGmDocs 失败: boom", GmDocStoreText.listFailed() + "boom");
    }

    @Test
    public void singleDocLogs() {
        assertEquals("getGmDoc 失败: boom", GmDocStoreText.getFailed() + "boom");
        assertEquals("getGmDocPreview 失败: boom", GmDocStoreText.previewFailed() + "boom");
    }

    @Test
    public void chunkFailureLeavesOffsetToCaller() {
        assertEquals("getGmDocContent 分块读取失败 off=", GmDocStoreText.contentChunkFailed());
        assertEquals("getGmDocContent 分块读取失败 off=4096: boom",
                GmDocStoreText.contentChunkFailed() + 4096 + ": " + "boom");
    }

    @Test
    public void allPrefixesEndWithSeparator() {
        assertTrue(GmDocStoreText.ensureTableFailed().endsWith(": "));
        assertTrue(GmDocStoreText.contentChunkFailed().endsWith("off="));
    }
}