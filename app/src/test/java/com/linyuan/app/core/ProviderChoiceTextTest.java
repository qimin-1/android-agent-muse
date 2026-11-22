package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for provider rows in the task provider picker. */
public class ProviderChoiceTextTest {

    @Test
    public void configuredNameIsUsedAsIs() {
        assertEquals("我的服务商", ProviderChoiceText.name("我的服务商", 7L));
    }

    @Test
    public void missingNameFallsBackToId() {
        assertEquals("服务商 7", ProviderChoiceText.name(null, 7L));
        assertEquals("服务商 7", ProviderChoiceText.name("", 7L));
    }

    @Test
    public void subtitleShowsUrlAndModelCount() {
        assertEquals("https://api.example.com/v1　·　3 个模型",
                ProviderChoiceText.subtitle("https://api.example.com/v1", 3));
    }

    @Test
    public void nullUrlBecomesAnEmptyPrefix() {
        assertEquals("　·　0 个模型", ProviderChoiceText.subtitle(null, 0));
    }

    @Test
    public void emptyUrlStillShowsTheCount() {
        assertEquals("　·　12 个模型", ProviderChoiceText.subtitle("", 12));
    }
}