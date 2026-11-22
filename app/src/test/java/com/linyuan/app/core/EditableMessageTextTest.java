package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EditableMessageTextTest {

    @Test
    public void plainTextIsKeptVerbatim() {
        EditableMessageText r = EditableMessageText.of("  你好，帮我看看这个  ");
        assertEquals("你好，帮我看看这个", r.text);
        assertFalse(r.hadAttachment);
    }

    @Test
    public void attachmentMarkersAreCutOffAndFlagged() {
        EditableMessageText r = EditableMessageText.of("看看这张图\n@@IMG:/sdcard/a.png");
        assertEquals("看看这张图", r.text);
        assertTrue(r.hadAttachment);
    }

    @Test
    public void earliestMarkerWinsRegardlessOfOrderInList() {
        String raw = "正文\n@@TOOLS:🔧 web_search(天气)\n@@IMG:/sdcard/b.png";
        EditableMessageText r = EditableMessageText.of(raw);
        assertEquals("正文", r.text);
        assertTrue(r.hadAttachment);
    }

    @Test
    public void docAndDurationAndThinkingAndMemoryMarkersAllCut() {
        assertTrue(EditableMessageText.of("问\n@@DOC:说明.md\n正文").hadAttachment);
        assertTrue(EditableMessageText.of("问\n@@DUR:1234").hadAttachment);
        assertTrue(EditableMessageText.of("问\n@@THINKING:想").hadAttachment);
        assertTrue(EditableMessageText.of("问\n@@MEMUSE:1\n7").hadAttachment);
    }

    @Test
    public void nullAndEmptyAreSafe() {
        assertEquals("", EditableMessageText.of(null).text);
        assertFalse(EditableMessageText.of(null).hadAttachment);
        assertEquals("", EditableMessageText.of("").text);
        assertFalse(EditableMessageText.of("").hadAttachment);
    }

    @Test
    public void markerTextInsideBodyIsTreatedAsMarker() {
        EditableMessageText r = EditableMessageText.of("说明 @@IMG: 的用法");
        assertEquals("说明", r.text);
        assertTrue(r.hadAttachment);
    }
}
