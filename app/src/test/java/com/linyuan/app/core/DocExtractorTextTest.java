package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r594：锁定文档抽取的拒收/失败文案与乱码占比句。 */
public class DocExtractorTextTest {

    @Test
    public void emptyAndTooLarge() {
        assertEquals("文件为空", DocExtractorText.fileEmpty());
        assertEquals("文件超过 5MB 上限，未导入", DocExtractorText.tooLarge());
    }

    @Test
    public void readAndDecodeFailures() {
        assertEquals("读取失败：boom", DocExtractorText.readFailed() + "boom");
        assertEquals("未能解码为文本（UTF-8/GBK 均失败）", DocExtractorText.decodeFailed());
        assertTrue(DocExtractorText.readFailed().endsWith("："));
    }

    @Test
    public void binaryAndScannedPdf() {
        assertEquals("这是图片/音视频等二进制文件，不能当文本文档导入。"
                + "图片请在对话里点 📷 发送，我才能看到它并识别内容。", DocExtractorText.binaryNotText());
        assertEquals("PDF 无法提取文字（可能是扫描件/图片型 PDF）", DocExtractorText.scannedPdf());
    }

    @Test
    public void garbledSentenceCarriesPercent() {
        assertEquals("这个文件不是文本（37% 的内容无法解码），不能导入。图片请用对话里的 📷 发送。",
                DocExtractorText.garbledTooMuch(37));
        assertTrue(DocExtractorText.garbledTooMuch(5).contains("5%"));
    }
}