package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class DurationMarkerTest {

    @Test
    public void stripRemovesMarkerLine() {
        assertEquals("你好", DurationMarker.strip("你好\n@@DUR:3210"));
    }

    @Test
    public void stripKeepsOtherLines() {
        assertEquals("第一行\n第二行", DurationMarker.strip("第一行\n@@DUR:500\n第二行"));
    }

    @Test
    public void stripWithoutMarkerIsNoop() {
        assertEquals("纯文本", DurationMarker.strip("纯文本"));
    }

    @Test
    public void stripNullIsNull() {
        assertNull(DurationMarker.strip(null));
    }

    @Test
    public void stripToleratesIndentedMarker() {
        assertEquals("内容", DurationMarker.strip("内容\n   @@DUR:123"));
    }

    @Test
    public void durationIsParsed() {
        assertEquals(3210L, DurationMarker.durationMs("你好\n@@DUR:3210"));
    }

    @Test
    public void durationReadsOnlyFirstLineAfterMarker() {
        assertEquals(777L, DurationMarker.durationMs("@@DUR:777\n后面的内容"));
    }

    @Test
    public void durationMissingMarkerIsZero() {
        assertEquals(0L, DurationMarker.durationMs("没有标记"));
        assertEquals(0L, DurationMarker.durationMs(null));
    }

    @Test
    public void durationNonNumericIsZero() {
        assertEquals(0L, DurationMarker.durationMs("@@DUR:abc"));
    }

    @Test
    public void stripAndDurationAgree() {
        String raw = "语音内容\n@@DUR:4567";
        assertEquals("语音内容", DurationMarker.strip(raw));
        assertEquals(4567L, DurationMarker.durationMs(raw));
    }
}
