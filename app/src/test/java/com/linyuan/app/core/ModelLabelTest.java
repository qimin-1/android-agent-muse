package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Behavior tests for the short model label shown above the input box. */
public class ModelLabelTest {

    @Test
    public void nullAndBlankShowPlaceholder() {
        assertEquals("选模型", ModelLabel.shortName(null));
        assertEquals("选模型", ModelLabel.shortName(""));
        assertEquals("选模型", ModelLabel.shortName("   "));
    }

    @Test
    public void plainNameIsTrimmedAndLowercased() {
        assertEquals("gpt-4o", ModelLabel.shortName("  GPT-4O  "));
    }

    @Test
    public void providerPrefixIsRemoved() {
        assertEquals("gpt-4o", ModelLabel.shortName("openai/GPT-4O"));
    }

    @Test
    public void lastSlashWins() {
        assertEquals("qwen-plus", ModelLabel.shortName("vendor/team/Qwen-Plus"));
    }

    @Test
    public void trailingSlashStaysInTheLabel() {
        assertEquals("provider/beta/", ModelLabel.shortName("Provider/Beta/"));
    }

    @Test
    public void unknownModelIsExact() {
        assertEquals("未知模型", ModelLabel.unknownModel());
    }
}