package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SseLineTest {

    @Test public void plainDataLineYieldsPayload() {
        assertEquals("{\"a\":1}", SseLine.payload("data: {\"a\":1}"));
        assertEquals("{\"a\":1}", SseLine.payload("data:{\"a\":1}"));
    }

    @Test public void surroundingWhitespaceIsTrimmed() {
        assertEquals("x", SseLine.payload("   data:   x   "));
    }

    @Test public void nonDataLinesAreIgnored() {
        assertNull(SseLine.payload("event: message"));
        assertNull(SseLine.payload(": keep-alive"));
        assertNull(SseLine.payload(""));
        assertNull(SseLine.payload("   "));
        assertNull(SseLine.payload(null));
        assertNull(SseLine.payload("dat: x"));
    }

    @Test public void doneMarkerIsRecognised() {
        assertTrue(SseLine.isDone(SseLine.payload("data: [DONE]")));
        assertTrue(SseLine.isDone(SseLine.payload("data:[DONE]")));
        assertFalse(SseLine.isDone(SseLine.payload("data: [done]")));
        assertFalse(SseLine.isDone(SseLine.payload("data: {\"x\":1}")));
    }

    @Test public void emptyPayloadIsNotDone() {
        assertEquals("", SseLine.payload("data:"));
        assertFalse(SseLine.isDone(""));
    }
}
