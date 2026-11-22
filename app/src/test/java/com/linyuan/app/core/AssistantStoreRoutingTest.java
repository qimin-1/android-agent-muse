package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Behavior tests for the main-store to assistant-store routing table. */
public class AssistantStoreRoutingTest {

    @Test
    public void assistantOffAlwaysUsesTheUserStore() {
        assertEquals("memory", AssistantStoreRouting.forStore("order", false));
        assertEquals("memory", AssistantStoreRouting.forStore("episode", false));
        assertEquals("memory", AssistantStoreRouting.forStore("unknown", false));
    }

    @Test
    public void assistantOffIgnoresNull() {
        assertEquals("memory", AssistantStoreRouting.forStore(null, false));
    }

    @Test
    public void orderAndUserMapToTheAssistantOrderStore() {
        assertEquals("asst:order", AssistantStoreRouting.forStore("order", true));
        assertEquals("asst:order", AssistantStoreRouting.forStore("user", true));
    }

    @Test
    public void episodeAndMemoryMapToTheAssistantEpisodeStore() {
        assertEquals("asst:episode", AssistantStoreRouting.forStore("episode", true));
        assertEquals("asst:episode", AssistantStoreRouting.forStore("memory", true));
    }

    @Test
    public void judgeMapsToTheAssistantJudgeStore() {
        assertEquals("asst:judge", AssistantStoreRouting.forStore("judge", true));
    }

    @Test
    public void selfMapsToTheAssistantSelfStore() {
        assertEquals("asst:self", AssistantStoreRouting.forStore("self", true));
    }

    @Test
    public void unknownStorePassesThroughUnchanged() {
        assertEquals("custom", AssistantStoreRouting.forStore("custom", true));
    }

    @Test
    public void nullWithAssistantStaysNull() {
        assertNull(AssistantStoreRouting.forStore(null, true));
    }
}