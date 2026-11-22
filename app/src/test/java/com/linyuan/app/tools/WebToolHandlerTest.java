package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WebToolHandlerTest {

    @Test
    public void webToolsAreHandledHere() {
        assertTrue(WebToolHandler.handles("web_search"));
        assertTrue(WebToolHandler.handles("fetch_url"));
    }

    @Test
    public void otherToolsAreLeftToTheDispatcher() {
        assertFalse(WebToolHandler.handles("web_link"));
        assertFalse(WebToolHandler.handles(""));
    }

    @Test
    public void shortSnippetIsUntouched() {
        String s = "short";
        assertEquals(s, WebToolHandler.trimSnippet(s, 8000));
    }

    @Test
    public void longSnippetIsCutToLimitPlusEllipsis() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 900; i++) sb.append("0123456789");
        String s = sb.toString();
        String cut = WebToolHandler.trimSnippet(s, 8000);
        assertEquals(8001, cut.length());
        assertEquals(s.substring(0, 8000) + "…", cut);
    }

    @Test
    public void exactlyLimitSnippetIsUntouched() {
        String s = "0123456789";
        assertEquals(s, WebToolHandler.trimSnippet(s, 10));
    }
}
