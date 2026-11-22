package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class GmImageVisionTest {

    @Test
    public void noMarkerPassesThroughUnchanged() {
        String text = "大家好，这是今天的讨论";
        GmImageVision.Result r = GmImageVision.describe(text, path -> "不该被调用");
        assertEquals(text, r.text);
        assertEquals(0, r.failed);
    }

    @Test
    public void nullTextReturnsNull() {
        GmImageVision.Result r = GmImageVision.describe(null, path -> "x");
        assertNull(r.text);
        assertEquals(0, r.failed);
    }

    @Test
    public void successReplacesMarkerWithDescription() {
        String text = "看这张图\n@@IMG:/sdcard/a.jpg";
        GmImageVision.Result r = GmImageVision.describe(text, path -> {
            assertEquals("/sdcard/a.jpg", path);
            return "一只橘猫趴在键盘上";
        });
        assertTrue(r.text.contains("【用户发来的图片 1，图片识别模型识别出的内容：】"));
        assertTrue(r.text.contains("一只橘猫趴在键盘上"));
        assertFalse(r.text.contains("@@IMG:"));
        assertEquals(0, r.failed);
    }

    @Test
    public void failureKeepsMarkerAndCounts() {
        String text = "@@IMG:/sdcard/a.jpg";
        GmImageVision.Result r = GmImageVision.describe(text, path -> null);
        assertTrue(r.text.contains("@@IMG:/sdcard/a.jpg"));
        assertTrue(r.text.contains("【这张图片这次没识别成功"));
        assertEquals(1, r.failed);
    }

    @Test
    public void blankDescriptionCountsAsFailure() {
        GmImageVision.Result r = GmImageVision.describe("@@IMG:/a.jpg", path -> "   ");
        assertEquals(1, r.failed);
        assertTrue(r.text.contains("@@IMG:/a.jpg"));
    }

    @Test
    public void describerExceptionCountsAsFailure() {
        GmImageVision.Result r = GmImageVision.describe("@@IMG:/a.jpg", path -> {
            throw new IllegalStateException("网络炸了");
        });
        assertEquals(1, r.failed);
        assertTrue(r.text.contains("@@IMG:/a.jpg"));
    }

    @Test
    public void multipleImagesAreNumberedInOrder() {
        String text = "@@IMG:/a.jpg\n中间一行\n@@IMG:/b.jpg";
        GmImageVision.Result r = GmImageVision.describe(text, path -> "描述:" + path);
        assertTrue(r.text.contains("【用户发来的图片 1，图片识别模型识别出的内容：】\n描述:/a.jpg"));
        assertTrue(r.text.contains("【用户发来的图片 2，图片识别模型识别出的内容：】\n描述:/b.jpg"));
        assertTrue(r.text.contains("中间一行"));
        assertEquals(0, r.failed);
    }

    @Test
    public void mixedSuccessAndFailureCountsOnlyFailures() {
        String text = "@@IMG:/ok.jpg\n@@IMG:/bad.jpg";
        GmImageVision.Result r = GmImageVision.describe(text,
                path -> "/ok.jpg".equals(path) ? "能看清" : null);
        assertEquals(1, r.failed);
        assertTrue(r.text.contains("能看清"));
        assertTrue(r.text.contains("@@IMG:/bad.jpg"));
    }

    @Test
    public void nullDescriberFailsAllImages() {
        GmImageVision.Result r = GmImageVision.describe("@@IMG:/a.jpg\n@@IMG:/b.jpg", null);
        assertEquals(2, r.failed);
    }

    @Test
    public void pendingVisionIndexFindsLatestUnprocessedOwnImage() {
        List<String> speakers = Arrays.asList("我", "张三", "我", "李四");
        List<String> contents = Arrays.asList(
                "@@IMG:/a.jpg\n【用户发来的图片 1，图片识别模型识别出的内容：】\n猫",
                "同意",
                "@@IMG:/b.jpg",
                "好的");
        assertEquals(2, GmImageVision.pendingVisionIndex(speakers, contents));
    }

    @Test
    public void pendingVisionIndexIgnoresProcessedAndOthersImages() {
        List<String> speakers = Arrays.asList("我", "张三");
        List<String> contents = Arrays.asList(
                "@@IMG:/a.jpg\n【用户发来的图片 1，图片识别模型识别出的内容：】\n猫",
                "@@IMG:/b.jpg");
        assertEquals(-1, GmImageVision.pendingVisionIndex(speakers, contents));
    }

    @Test
    public void pendingVisionIndexHandlesEmptyAndNull() {
        assertEquals(-1, GmImageVision.pendingVisionIndex(null, null));
        assertEquals(-1, GmImageVision.pendingVisionIndex(Collections.emptyList(), Collections.emptyList()));
        List<String> speakers = Collections.singletonList("我");
        assertEquals(-1, GmImageVision.pendingVisionIndex(speakers, Collections.emptyList()));
    }

    @Test
    public void pendingVisionIndexToleratesNullContent() {
        List<String> speakers = Arrays.asList("我", "我");
        List<String> contents = Arrays.asList(null, "@@IMG:/x.jpg");
        assertEquals(1, GmImageVision.pendingVisionIndex(speakers, contents));
    }

    @Test
    public void resultTextIsTrimmed() {
        GmImageVision.Result r = GmImageVision.describe("\n\n@@IMG:/a.jpg\n\n", path -> "图");
        assertNotNull(r.text);
        assertFalse(r.text.startsWith("\n"));
        assertFalse(r.text.endsWith("\n"));
    }
}
