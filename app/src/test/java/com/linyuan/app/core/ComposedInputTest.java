package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ComposedInputTest {

    @Test public void plainTextPassesThrough() {
        ComposedInput.Parts p = ComposedInput.parse("你好");
        assertEquals("你好", p.text);
        assertNull(p.imagePath);
        assertNull(p.docBody);
    }

    @Test public void docBodyIsExtractedAndRemoved() {
        ComposedInput.Parts p = ComposedInput.parse("看看这个\n@@DOC:正文第一行\n第二行");
        assertEquals("看看这个", p.text);
        assertEquals("正文第一行\n第二行", p.docBody);
        assertNull(p.imagePath);
    }

    @Test public void docStopsAtNextMarker() {
        ComposedInput.Parts p = ComposedInput.parse("@@DOC:文档内容@@IMG:/sdcard/a.png");
        assertEquals("文档内容", p.docBody);
        assertEquals("/sdcard/a.png", p.imagePath);
        // 正文被剥掉后只剩附件，按图片附件兜底（与重构前一致）
        assertEquals(ComposedInput.FALLBACK_IMAGE, p.text);
    }

    @Test public void imagePathStopsAtNewlineAndKeepsTrailingText() {
        ComposedInput.Parts p = ComposedInput.parse("看图\n@@IMG:/sdcard/b.jpg\n后面的话");
        assertEquals("/sdcard/b.jpg", p.imagePath);
        assertEquals("看图\n\n后面的话", p.text);
    }

    @Test public void emptyInputFallsBackByAttachmentKind() {
        assertEquals(ComposedInput.FALLBACK_IMAGE, ComposedInput.parse("@@IMG:/x.png").text);
        assertEquals(ComposedInput.FALLBACK_DOC, ComposedInput.parse("@@DOC:内容").text);
        assertEquals("", ComposedInput.parse("").text);
        assertEquals("", ComposedInput.parse(null).text);
    }

    @Test public void bothMarkersKeepOnlyFirstDocBody() {
        ComposedInput.Parts p = ComposedInput.parse("@@IMG:/a.png@@DOC:正文");
        assertEquals("/a.png", p.imagePath);
        assertEquals("正文", p.docBody);
    }
}
