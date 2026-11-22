package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SettingsCarryOverTest {

    @Test
    public void carriesPersonaCompactionAndMemoryModelFields() {
        AppSettings src = new AppSettings();
        src.personaDistillEnabled = true;
        src.personaModel = "persona-m";
        src.personaBaseUrl = "https://p.example/v1";
        src.personaApiKey = "pk";
        src.personaProfile = "profile";
        src.personaDistilledMsgCount = 12;
        src.personaLastDistillAt = 1700000000000L;
        src.personaDistillInterval = 7;
        src.personaThinkLevel = 3;

        src.compactEnabled = true;
        src.compactModel = "compact-m";
        src.compactBaseUrl = "https://c.example/v1";
        src.compactApiKey = "ck";
        src.compactTriggerTokens = 90000;
        src.compactThinkLevel = 1;

        src.memoryModel = "mem-m";
        src.memoryBaseUrl = "https://m.example/v1";
        src.memoryApiKey = "mk";
        src.memoryIdleSeconds = 45;
        src.memoryThinkLevel = 4;
        src.memoryPinnedNotes = "pinned";

        src.voiceprintEnrolled = true;
        src.voiceprintEmbedding = "embedding-blob";

        AppSettings dst = new AppSettings();
        SettingsCarryOver.carryPlain(dst, src);

        assertEquals("persona-m", dst.personaModel);
        assertEquals("https://p.example/v1", dst.personaBaseUrl);
        assertEquals("pk", dst.personaApiKey);
        assertTrue(dst.personaDistillEnabled);
        assertEquals("profile", dst.personaProfile);
        assertEquals(12, dst.personaDistilledMsgCount);
        assertEquals(1700000000000L, dst.personaLastDistillAt);
        assertEquals(7, dst.personaDistillInterval);
        assertEquals(3, dst.personaThinkLevel);

        assertEquals("compact-m", dst.compactModel);
        assertTrue(dst.compactEnabled);
        assertEquals(90000, dst.compactTriggerTokens);
        assertEquals(1, dst.compactThinkLevel);

        assertEquals("mem-m", dst.memoryModel);
        assertEquals("mk", dst.memoryApiKey);
        assertEquals(45, dst.memoryIdleSeconds);
        assertEquals(4, dst.memoryThinkLevel);
        assertEquals("pinned", dst.memoryPinnedNotes);

        assertTrue(dst.voiceprintEnrolled);
        assertEquals("embedding-blob", dst.voiceprintEmbedding);
    }

    @Test
    public void carryPlainDoesNotTouchFieldsWithUiControls() {
        AppSettings src = new AppSettings();
        src.model = "src-model";
        src.apiKey = "src-key";
        src.baseUrl = "https://src/v1";
        src.temperature = "0.9";

        AppSettings dst = new AppSettings();
        SettingsCarryOver.carryPlain(dst, src);

        assertEquals("deepseek-v4-flash-0731", dst.model);
        assertEquals("", dst.apiKey);
        assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1", dst.baseUrl);
        assertEquals("0.6", dst.temperature);
    }

    @Test
    public void thresholdUsesFallbackWhenUnparsable() {
        assertEquals(0.72, SettingsCarryOver.voiceprintThreshold("", 0.72), 0.0001);
        assertEquals(0.72, SettingsCarryOver.voiceprintThreshold("abc", 0.72), 0.0001);
        assertEquals(0.72, SettingsCarryOver.voiceprintThreshold(null, 0.72), 0.0001);
    }

    @Test
    public void thresholdClampsToRange() {
        assertEquals(0.10, SettingsCarryOver.voiceprintThreshold("0.01", 0.5), 0.0001);
        assertEquals(0.95, SettingsCarryOver.voiceprintThreshold("9", 0.5), 0.0001);
        assertEquals(0.66, SettingsCarryOver.voiceprintThreshold(" 0.66 ", 0.5), 0.0001);
    }
}
