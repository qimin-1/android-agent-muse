package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WebLinkToolHandlerTest {

    @Test
    public void webLinkIsHandledHere() {
        assertTrue(WebLinkToolHandler.handles("web_link"));
    }

    @Test
    public void neighbouringToolsAreLeftToOtherHandlers() {
        assertFalse(WebLinkToolHandler.handles("diary"));
        assertFalse(WebLinkToolHandler.handles(""));
    }
}
