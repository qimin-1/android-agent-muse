package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 图片/文档导入提示的行为测试。 */
public class ImportStatusTextTest {

    @Test
    public void readingKeepsLabel() {
        assertEquals("正在读取照片…", ImportStatusText.reading("照片"));
    }

    @Test
    public void readingDocReusesLabel() {
        assertEquals("正在读取文档…", ImportStatusText.reading("文档"));
    }

    @Test
    public void readFailedKeepsLabel() {
        assertEquals("照片读取失败", ImportStatusText.readFailed("照片"));
    }

    @Test
    public void addedToInputKeepsLabel() {
        assertEquals("图片已加入输入框，点发送让群里 AI 讨论",
                ImportStatusText.addedToInput("图片"));
    }

    @Test
    public void importedKeepsLabel() {
        assertEquals("已导入照片", ImportStatusText.imported("照片"));
    }

    @Test
    public void addedPendingKeepsLabel() {
        assertEquals("图片已加入待发送", ImportStatusText.addedPending("图片"));
    }

    @Test
    public void saveFailedKeepsLabel() {
        assertEquals("照片保存失败", ImportStatusText.saveFailed("照片"));
    }

    @Test
    public void docReadFailedKeepsMessage() {
        assertEquals("读取文档失败：boom", ImportStatusText.docReadFailed("boom"));
    }

    @Test
    public void docReadFailedKeepsNullAsText() {
        assertEquals("读取文档失败：null", ImportStatusText.docReadFailed(null));
    }

    @Test
    public void docPickFailedKeepsMessage() {
        assertEquals("选择文档失败：bad", ImportStatusText.docPickFailed("bad"));
    }
}