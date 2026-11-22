package com.linyuan.app.core;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AssistantReplyStoredTest {

    @Test
    public void plainReplyStaysUntouched() {
        assertEquals("你好", AssistantReplyStored.build("你好", null, null, null, true, null, null, null));
    }

    @Test
    public void failureIsAppendedAsErrMarkerWithNewlinesFlattened() {
        String s = AssistantReplyStored.build("答", "超时\n重试失败", null, null, true, null, null, null);
        assertTrue(s.startsWith("答\n@@ERR:"));
        assertFalse(s.contains("超时\n重试失败"));
        assertTrue(s.contains("超时 重试失败"));
    }

    @Test
    public void memoryReceiptCarriesCountThenIdList() {
        String s = AssistantReplyStored.build("答", null, Arrays.asList(3L, 7L), null, true, null, null, null);
        assertTrue(s.contains("\n@@MEMUSE:2\n3,7"));
    }

    @Test
    public void thinkingIsIncludedOnlyWhenEnabled() {
        assertTrue(AssistantReplyStored.build("答", null, null, "想了想", true, null, null, null)
                .contains("\n@@THINKING:想了想"));
        assertFalse(AssistantReplyStored.build("答", null, null, "想了想", false, null, null, null)
                .contains("@@THINKING:"));
    }

    @Test
    public void toolLogIsIncludedWhenNonBlank() {
        assertTrue(AssistantReplyStored.build("答", null, null, null, true, "🔧 tap(x)", null, null)
                .contains("\n@@TOOLS:🔧 tap(x)"));
        assertFalse(AssistantReplyStored.build("答", null, null, null, true, "   ", null, null)
                .contains("@@TOOLS:"));
    }

    @Test
    public void generatedImagesAddImgAndModelMarkers() {
        List<String> imgs = Arrays.asList("/sdcard/a.png", "/sdcard/b.png");
        String s = AssistantReplyStored.build("画好了", null, null, null, true, null, imgs, "shijue");
        assertTrue(s.contains("\n@@IMG:/sdcard/a.png"));
        assertTrue(s.contains("\n@@IMG:/sdcard/b.png"));
        assertTrue(s.contains("\n@@IMGMODEL:shijue"));
    }

    @Test
    public void imageModelIsDroppedWhenThereAreNoImages() {
        String s = AssistantReplyStored.build("答", null, null, null, true, null, Collections.emptyList(), "shijue");
        assertFalse(s.contains("@@IMGMODEL:"));
    }

    @Test
    public void markersKeepExpectedOrder() {
        String s = AssistantReplyStored.build("答", "失败", Arrays.asList(1L), "想", true,
                "🔧 a()", Arrays.asList("/x.png"), "m");
        int err = s.indexOf("@@ERR:");
        int mem = s.indexOf("@@MEMUSE:");
        int think = s.indexOf("@@THINKING:");
        int tools = s.indexOf("@@TOOLS:");
        int img = s.indexOf("@@IMG:");
        assertTrue(err > 0 && mem > err && think > mem && tools > think && img > tools);
    }

    @Test
    public void emptyReplyFallbackDependsOnToolLog() {
        assertTrue(AssistantReplyStored.emptyReplyFallback(true).contains("工具调用"));
        assertTrue(AssistantReplyStored.emptyReplyFallback(false).contains("没有拿到回复内容"));
    }
}
