package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for provider base URL normalization. */
public class BaseUrlTextTest {

    @Test
    public void nullAndBlankBecomeEmpty() {
        assertEquals("", BaseUrlText.normalize(null));
        assertEquals("", BaseUrlText.normalize(""));
        assertEquals("", BaseUrlText.normalize("   "));
    }

    @Test
    public void plainUrlIsPreserved() {
        assertEquals("https://api.example.com/v1",
                BaseUrlText.normalize("https://api.example.com/v1"));
        assertEquals("HTTPS://API.EXAMPLE.COM:8443/v1",
                BaseUrlText.normalize("HTTPS://API.EXAMPLE.COM:8443/v1"));
    }

    @Test
    public void trailingSlashesAreRemoved() {
        assertEquals("https://api.example.com",
                BaseUrlText.normalize("https://api.example.com/"));
        assertEquals("https://api.example.com/v1",
                BaseUrlText.normalize("https://api.example.com/v1///"));
    }

    @Test
    public void surroundingWhitespaceIsTrimmed() {
        assertEquals("https://api.example.com/v1",
                BaseUrlText.normalize("  https://api.example.com/v1///  "));
    }

    @Test
    public void onlySlashesBecomeEmpty() {
        assertEquals("", BaseUrlText.normalize("/"));
        assertEquals("", BaseUrlText.normalize("///"));
    }
}