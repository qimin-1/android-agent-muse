package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DiaryToolHandlerTest {

    @Test
    public void diaryIsHandledHere() {
        assertTrue(DiaryToolHandler.handles("diary"));
    }

    @Test
    public void neighbouringToolsAreLeftToOtherHandlers() {
        assertFalse(DiaryToolHandler.handles("web_link"));
        assertFalse(DiaryToolHandler.handles(""));
    }
}
