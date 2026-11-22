package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Behavior tests for model-name membership in a provider list. */
public class ModelMatchTest {

    @Test
    public void nullAndBlankNeverMatch() {
        assertFalse(ModelMatch.contains(null, "gpt-4o"));
        assertFalse(ModelMatch.contains(Collections.emptyList(), "gpt-4o"));
        assertFalse(ModelMatch.contains(Arrays.asList("gpt-4o"), null));
        assertFalse(ModelMatch.contains(Arrays.asList("gpt-4o"), ""));
        assertFalse(ModelMatch.contains(Arrays.asList("gpt-4o"), "   "));
    }

    @Test
    public void exactNameMatches() {
        assertTrue(ModelMatch.contains(Arrays.asList("qwen-plus", "gpt-4o"), "gpt-4o"));
    }

    @Test
    public void caseAndWhitespaceAreIgnored() {
        assertTrue(ModelMatch.contains(Arrays.asList("  GPT-4O  "), " gpt-4o "));
    }

    @Test
    public void nullEntriesAreSkipped() {
        assertTrue(ModelMatch.contains(Arrays.asList(null, "qwen-plus"), "Qwen-Plus"));
        assertFalse(ModelMatch.contains(Arrays.asList(null, "qwen-plus"), "gpt-4o"));
    }

    @Test
    public void prefixIsNotAMatch() {
        assertFalse(ModelMatch.contains(Arrays.asList("gpt-4o"), "gpt-4"));
        assertFalse(ModelMatch.contains(Arrays.asList("gpt-4"), "gpt-4o"));
    }
}