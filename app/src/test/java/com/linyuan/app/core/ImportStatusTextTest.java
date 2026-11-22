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

    @Test
    public void noneSelectedIsExact() {
        assertEquals("未选择文件", ImportStatusText.noneSelected());
    }

    @Test
    public void importingCountsDocuments() {
        assertEquals("正在导入 1 个文档…", ImportStatusText.importing(1));
        assertEquals("正在导入 3 个文档…", ImportStatusText.importing(3));
    }

    @Test
    public void importingKeepsZeroAsIs() {
        assertEquals("正在导入 0 个文档…", ImportStatusText.importing(0));
    }

    @Test
    public void docTruncatedShowsLoadedAndRawCounts() {
        assertEquals("已导入 1200 字（原件 5000 字，超出部分未载入）",
                ImportStatusText.docTruncated(1200, 5000));
    }

    @Test
    public void docCompleteShowsRawCount() {
        assertEquals("已完整导入 5000 字", ImportStatusText.docComplete(5000));
    }

    @Test
    public void unnamedDocumentIsExact() {
        assertEquals("未命名文档", ImportStatusText.unnamedDocument());
    }

    @Test
    public void cannotOpenFileIsExact() {
        assertEquals("无法打开文件", ImportStatusText.cannotOpenFile());
    }

    @Test
    public void documentLabelIsExact() {
        assertEquals("文档", ImportStatusText.documentLabel());
    }

    @Test
    public void imageLabelIsExact() {
        assertEquals("图片", ImportStatusText.imageLabel());
    }

    @Test
    public void photoLabelIsExact() {
        assertEquals("照片", ImportStatusText.photoLabel());
    }

    @Test
    public void uploadedDocBlockWrapsContent() {
        assertEquals("\n\n【以下是用户上传的文档内容，请按要求回答】\n正文",
                ImportStatusText.uploadedDocBlock("正文"));
    }

    @Test
    public void uploadedDocBlockKeepsEmpty() {
        assertEquals("\n\n【以下是用户上传的文档内容，请按要求回答】\n",
                ImportStatusText.uploadedDocBlock(""));
    }
}