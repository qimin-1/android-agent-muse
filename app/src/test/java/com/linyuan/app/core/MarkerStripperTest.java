package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MarkerStripperTest {

    @Test
    public void nullBecomesEmpty() {
        assertEquals("", MarkerStripper.stripAll(null));
        assertEquals("", MarkerStripper.stripKeepSections(null));
    }

    @Test
    public void plainTextSurvives() {
        assertEquals("你好\n世界", MarkerStripper.stripAll(" 你好\n世界 "));
    }

    @Test
    public void thinkingSectionMarkerCutsTheTail() {
        assertEquals("正文", MarkerStripper.stripAll("正文@@THINKING:想了很多"));
    }

    @Test
    public void toolsSectionMarkerCutsTheTail() {
        assertEquals("正文", MarkerStripper.stripAll("正文@@TOOLS:[{\"name\":\"x\"}]"));
    }

    @Test
    public void thinkingXmlTagsAreRemoved() {
        // 只折叠 3 个以上连续换行，标签移除留下的空行会保留（与旧实现一致）
        assertEquals("前\n\n后", MarkerStripper.stripAll("前\n<thinking>内部推理\n多行</thinking>\n后"));
        assertTrue(MarkerStripper.hasThinkingTags("<think time=\"1\">x</think>"));
        assertFalse(MarkerStripper.hasThinkingTags("普通文本"));
    }

    @Test
    public void memuseTwoLineBlockIsDropped() {
        assertEquals("A\n\nB", MarkerStripper.stripAll("A\n@@MEMUSE:1\n9,10\nB"));
    }

    @Test
    public void imageLineIsDropped() {
        assertEquals("A\n\nB", MarkerStripper.stripAll("A\n@@IMG:/sdcard/x.png\nB"));
    }

    @Test
    public void imageModelLinesAreDroppedEntirely() {
        assertEquals("A\nB", MarkerStripper.stripAll("A\n@@IMGMODEL:flux\nB"));
    }

    @Test
    public void durUptoErrLinesAreDropped() {
        assertEquals("A\n\nB", MarkerStripper.stripAll("A\n@@DUR:3.2\nB"));
        assertEquals("A\n\nB", MarkerStripper.stripAll("A\n@@UPTO:1\nB"));
        assertEquals("A\n\nB", MarkerStripper.stripAll("A\n@@ERR:模型超时\nB"));
    }

    @Test
    public void docMarkerTurnsIntoDocumentHeader() {
        String out = MarkerStripper.stripAll("看这个\n@@DOC:笔记.txt\n第一行\n第二行");
        assertEquals("看这个\n【用户随消息发来的文档：笔记.txt】\n第一行\n第二行", out);
    }

    @Test
    public void docMarkerWithoutBodyIsDropped() {
        assertEquals("看这个", MarkerStripper.stripAll("看这个\n@@DOC:笔记.txt\n"));
    }

    @Test
    public void finalAndConfirmMarkersAreRemoved() {
        assertEquals("正文", MarkerStripper.stripAll("正文@@FINALV:2"));
        assertEquals("正文", MarkerStripper.stripAll("正文@@CONFIRM:1"));
    }

    @Test
    public void memoryLinesAreDropped() {
        assertEquals("A\nB", MarkerStripper.stripAll("A\n@@MEMORY:1,2\nB"));
    }

    @Test
    public void nativeToolSyntaxIsRemoved() {
        assertEquals("前\n\n后", MarkerStripper.stripAll("前\n<tool_calls>{\"name\":\"x\"}</tool_calls>\n后"));
        assertEquals("前\n\n后", MarkerStripper.stripAll("前\n<tool_call>{\"name\":\"x\"}</tool_call>\n后"));
    }

    @Test
    public void keepSectionsOnlyDropsThinkingAndFinal() {
        String in = "正文\n@@TOOLS:[{\"name\":\"x\"}]\n@@FINALV:1";
        assertEquals("正文\n@@TOOLS:[{\"name\":\"x\"}]\n", MarkerStripper.stripKeepSections(in));
    }

    @Test
    public void finalMarkersHelperLeavesCleanTextAlone() {
        assertEquals("正文", MarkerStripper.stripFinalMarkers("正文"));
        assertEquals("正文", MarkerStripper.stripFinalMarkers("正文@@FINAL:"));
    }
}
