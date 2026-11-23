package com.linyuan.app.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r598：锁定发送链路的读取状态、兜底名与附件日志。 */
public class ChatSendTextTest {

    @Test
    public void readingState() {
        assertEquals("正在读取文档…", ChatSendText.readingDoc());
        assertEquals("文档读取失败", ChatSendText.readDocFailed());
        assertEquals("文档读取失败：boom", ChatSendText.readDocFailed("boom"));
    }

    @Test
    public void fallbackNames() {
        assertEquals("图片", ChatSendText.imageFallback());
        assertEquals("文档", ChatSendText.docFallback());
        assertEquals("附件", ChatSendText.attachmentFallback());
    }

    @Test
    public void attachmentLogs() {
        assertEquals("文档读取失败: boom", ChatSendText.docReadLog() + "boom");
        assertEquals("图片读取失败: boom", ChatSendText.imageReadLog() + "boom");
    }

    @Test
    public void prefixedAndPlainFailuresDiffer() {
        assertTrue(!ChatSendText.readDocFailed().equals(ChatSendText.readDocFailed("x")));
        assertTrue(ChatSendText.readDocFailed("x").startsWith(ChatSendText.readDocFailed()));
    }
}