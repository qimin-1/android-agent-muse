package com.linyuan.app.assistant;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ManageSubAgentToolTest {

    @Test
    public void keepsOnlyKnownToolsTrimmed() {
        List<String> out = ManageSubAgentTool.filterKnownTools(
                Arrays.asList(" take_screenshot ", "no-such-tool", "web_search", "", null));
        assertEquals(Arrays.asList("take_screenshot", "web_search"), out);
    }

    @Test
    public void nullToolListBecomesEmpty() {
        assertTrue(ManageSubAgentTool.filterKnownTools(null).isEmpty());
        assertTrue(ManageSubAgentTool.filterKnownTools(Collections.<String>emptyList()).isEmpty());
    }

    @Test
    public void ctxTokensFallsBackWhenNotPositive() {
        assertEquals(SubAgentRunner.DEFAULT_CTX_TOKENS, ManageSubAgentTool.normalizeCtxTokens(0));
        assertEquals(SubAgentRunner.DEFAULT_CTX_TOKENS, ManageSubAgentTool.normalizeCtxTokens(-5));
        assertEquals(32000, ManageSubAgentTool.normalizeCtxTokens(32000));
    }
}
