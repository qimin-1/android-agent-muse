package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VisionUserPromptTest {

    @Test
    public void withoutVisionTextOnlyModeHintAndContent() {
        assertEquals("[语音] 看看这个", VisionUserPrompt.build("[语音] ", "看看这个", null));
        assertEquals("[语音] 看看这个", VisionUserPrompt.build("[语音] ", "看看这个", "   "));
    }

    @Test
    public void visionTextIsAppendedUnderHeader() {
        String s = VisionUserPrompt.build("", "看看这个", "一只猫");
        assertTrue(s.startsWith("看看这个"));
        assertTrue(s.contains("[用户上传了这张图片，图片识别模型识别出的内容：]"));
        assertTrue(s.endsWith("一只猫"));
    }

    @Test
    public void nullInputsDoNotProduceNullLiteral() {
        String s = VisionUserPrompt.build(null, null, null);
        assertEquals("", s);
        assertFalse(s.contains("null"));
    }

    @Test
    public void questionFallsBackOnlyWhenBlank() {
        assertEquals("请看这张图片并回答", VisionUserPrompt.questionOr(null));
        assertEquals("请看这张图片并回答", VisionUserPrompt.questionOr("   "));
        assertEquals("看图", VisionUserPrompt.questionOr("  看图 "));
    }

    @Test
    public void storedContentMarksImagePathOrNotesMissingPath() {
        assertEquals("看图\n@@IMG:/sdcard/a.jpg", VisionUserPrompt.storedContent("看图", "/sdcard/a.jpg"));
        assertEquals("看图（附图片）", VisionUserPrompt.storedContent("看图", null));
    }

    @Test
    public void memoryEntryUsesFixedPrefix() {
        assertEquals("[图片识别模型描述] 一只猫", VisionUserPrompt.memoryEntry("一只猫"));
        assertEquals("[图片识别模型描述] null", VisionUserPrompt.memoryEntry(null));
    }

    @Test
    public void describePromptIsStable() {
        assertEquals("请详细描述这张图片的内容，用中文回答。", VisionUserPrompt.DESCRIBE_PROMPT);
    }

    @Test
    public void headerAppearsOnlyOnce() {
        String s = VisionUserPrompt.build("", "问", "描述");
        int first = s.indexOf("[用户上传了这张图片");
        assertEquals(first, s.lastIndexOf("[用户上传了这张图片"));
    }
}
