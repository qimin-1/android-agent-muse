package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HistoryToolHandlerTest {

    @Test
    public void historyToolsAreHandledHere() {
        assertTrue(HistoryToolHandler.handles("read_phone_history"));
        assertTrue(HistoryToolHandler.handles("search_sessions"));
    }

    @Test
    public void phoneStatusAndContactsAreLeftToThePhoneHandler() {
        assertFalse(HistoryToolHandler.handles("phone_status"));
        assertFalse(HistoryToolHandler.handles("contacts"));
        assertFalse(HistoryToolHandler.handles(""));
    }

    @Test
    public void limitFallsBackToTwentyWhenUnset() {
        assertEquals(20, HistoryToolHandler.normalizeLimit(0));
        assertEquals(20, HistoryToolHandler.normalizeLimit(-1));
        assertEquals(5, HistoryToolHandler.normalizeLimit(5));
    }

    @Test
    public void visibleContentDropsThinkingAndTrims() {
        assertEquals("你好", HistoryToolHandler.visibleContent("  你好  "));
        assertEquals("你好", HistoryToolHandler.visibleContent("你好@@THINKING:内部推理"));
        assertEquals("", HistoryToolHandler.visibleContent(null));
        assertEquals("", HistoryToolHandler.visibleContent("   "));
        assertEquals("", HistoryToolHandler.visibleContent("@@THINKING:只有思考"));
    }

    @Test
    public void textBeforeThinkingMarkerIsKeptEvenIfMarkerIsMidSentence() {
        assertEquals("前半句。", HistoryToolHandler.visibleContent("前半句。\n@@THINKING:后半句是思考"));
    }
}
