package com.linyuan.app.core;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SettingsPrefsTest {

    /** 落盘顺序 + 每个键的类型：改顺序/改类型都会让旧版本读到的 prefs 语义变化。 */
    private static final String CALL_ORDER = """
            S:mode
            S:baseUrl
            S:model
            S:apiKey
            S:chatBaseUrl
            S:chatModel
            S:chatApiKey
            S:language
            S:rate
            S:systemPrompt
            S:temperature
            S:maxTokens
            S:topP
            B:enableThinking
            B:enableDeepThinking
            I:thinkLevel5
            F:frequencyPenalty
            F:presencePenalty
            I:connectTimeout
            I:readTimeout
            B:memoryEnabled
            B:imeTypingEnabled
            B:imeRestoreAfterTyping
            B:memoryUseVector
            B:memoryUseLlmExtract
            B:entityEnabled
            F:memoryTimeDecay
            I:memoryExtractMaxTokens
            F:memoryExtractTemperature
            F:memoryWeightImportance
            F:memoryWeightVector
            F:memoryWeightTime
            S:memoryPinnedNotes
            S:embeddingModel
            S:embeddingBaseUrl
            S:embeddingApiKey
            I:contextBudgetTokens
            I:memoryStoreBudgetTokens
            I:shortTermBudgetTokens
            I:selfStoreBudgetTokens
            I:memorySearchLimit
            I:maxToolIterations
            B:useMemoryTools
            B:webSearchEnabled
            S:webSearchApiUrl
            S:searchBaseUrl
            S:searchApiKey
            I:searchCount
            S:searchFreshness
            I:searchMinGapSec
            I:searchPerMinute
            S:searchKeyPool
            I:searchPoolCooldownSec
            S:visionBaseUrl
            S:visionModel
            S:visionApiKey
            S:amapApiKey
            B:visionUseMainModel
            B:personaDistillEnabled
            S:personaModel
            S:personaBaseUrl
            S:personaApiKey
            B:compactEnabled
            S:compactModel
            S:compactBaseUrl
            S:memoryModel
            S:memoryBaseUrl
            S:memoryApiKey
            I:memoryIdleSeconds
            I:personaThinkLevel
            I:memoryThinkLevel
            I:compactThinkLevel
            S:compactApiKey
            I:compactTriggerTokens
            I:personaDistillInterval
            S:personaProfile
            I:personaDistilledMsgCount
            L:personaLastDistillAt
            B:voiceprintEnabled
            F:voiceprintThreshold
            """;

    private static final class FakeSink implements SettingsPrefs.Sink {
        final Map<String, Object> values = new LinkedHashMap<>();

        public void putString(String key, String value) { values.put(key, value); }

        public void putBoolean(String key, boolean value) { values.put(key, value); }

        public void putInt(String key, int value) { values.put(key, value); }

        public void putFloat(String key, float value) { values.put(key, value); }

        public void putLong(String key, long value) { values.put(key, value); }
    }

    @Test
    public void writesAllEightyKeysWithoutDuplicates() {
        FakeSink sink = new FakeSink();
        SettingsPrefs.write(sink, new AppSettings());
        assertEquals(80, sink.values.size());
        assertTrue(sink.values.containsKey("mode"));
        assertTrue(sink.values.containsKey("personaLastDistillAt"));
        assertTrue(sink.values.containsKey("compactApiKey"));
    }

    @Test
    public void keysKeepTheirOriginalTypes() {
        AppSettings s = new AppSettings();
        s.mode = "openai";
        s.enableThinking = true;
        s.thinkLevel = 3;
        s.frequencyPenalty = 0.5;
        s.personaLastDistillAt = 123456789L;
        s.memoryWeightTime = 0.7;
        FakeSink sink = new FakeSink();
        SettingsPrefs.write(sink, s);

        assertEquals("openai", sink.values.get("mode"));
        assertEquals(Boolean.TRUE, sink.values.get("enableThinking"));
        assertEquals(3, sink.values.get("thinkLevel5"));
        assertEquals(0.5f, (Float) sink.values.get("frequencyPenalty"), 0.0001f);
        assertEquals(123456789L, sink.values.get("personaLastDistillAt"));
        assertEquals(0.7f, (Float) sink.values.get("memoryWeightTime"), 0.0001f);
    }

    @Test
    public void keysKeepTheirCallOrderAndTypes() {
        List<String> log = new ArrayList<>();
        SettingsPrefs.Sink sink = new SettingsPrefs.Sink() {
            public void putString(String key, String value) { log.add("S:" + key); }

            public void putBoolean(String key, boolean value) { log.add("B:" + key); }

            public void putInt(String key, int value) { log.add("I:" + key); }

            public void putFloat(String key, float value) { log.add("F:" + key); }

            public void putLong(String key, long value) { log.add("L:" + key); }
        };
        SettingsPrefs.write(sink, new AppSettings());
        assertEquals(80, log.size());
        assertEquals(CALL_ORDER.trim(), String.join("\n", log));
    }
}
