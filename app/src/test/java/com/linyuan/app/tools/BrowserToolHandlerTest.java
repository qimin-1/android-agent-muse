package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BrowserToolHandlerTest {

    @Test
    public void handlesOnlyBrowserPrefix() {
        assertTrue(BrowserToolHandler.handles("browser_open"));
        assertTrue(BrowserToolHandler.handles("browser_close"));
        assertFalse(BrowserToolHandler.handles("browser"));
        assertFalse(BrowserToolHandler.handles("map_open"));
        assertFalse(BrowserToolHandler.handles(null));
    }

    @Test
    public void searchUrlEncodesQuery() {
        assertEquals("https://www.bing.com/search?q=a+b%26c", BrowserToolHandler.searchUrl(" a b&c "));
    }

    @Test
    public void searchUrlTrimsBlank() {
        assertEquals("https://www.bing.com/search?q=", BrowserToolHandler.searchUrl(null));
    }
}