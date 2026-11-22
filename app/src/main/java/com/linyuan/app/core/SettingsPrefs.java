package com.linyuan.app.core;

/**
 * AppSettings → SharedPreferences 的字段映射。
 * 只依赖一个五方法的 Sink，不碰 Android，键名/类型可以在 JVM 单测里钉死。
 */
public final class SettingsPrefs {

    public interface Sink {
        void putString(String key, String value);

        void putBoolean(String key, boolean value);

        void putInt(String key, int value);

        void putFloat(String key, float value);

        void putLong(String key, long value);
    }

    private SettingsPrefs() { }

    public static void write(Sink sink, AppSettings next) {
        writeMainModel(sink, next);
        writeSampling(sink, next);
        writeMemorySettings(sink, next);
        writeSearchSettings(sink, next);
        writeVisionSettings(sink, next);
        writeAuxModelSettings(sink, next);
        writePersonaSettings(sink, next);
    }

    private static void writeMainModel(Sink sink, AppSettings next) {
        sink.putString("mode", next.mode);
        sink.putString("baseUrl", next.baseUrl);
        sink.putString("model", next.model);
        sink.putString("apiKey", next.apiKey);

        sink.putString("chatBaseUrl", next.chatBaseUrl);
        sink.putString("chatModel", next.chatModel);
        sink.putString("chatApiKey", next.chatApiKey);
        sink.putString("language", next.language);
        sink.putString("rate", next.rate);
        sink.putString("systemPrompt", next.systemPrompt);
        sink.putString("temperature", next.temperature);
        sink.putString("maxTokens", next.maxTokens);
        sink.putString("topP", next.topP);
    }

    private static void writeSampling(Sink sink, AppSettings next) {
        sink.putBoolean("enableThinking", next.enableThinking);
        sink.putBoolean("enableDeepThinking", next.enableDeepThinking);
        sink.putInt("thinkLevel5", next.thinkLevel);
        sink.putFloat("frequencyPenalty", (float) next.frequencyPenalty);
        sink.putFloat("presencePenalty", (float) next.presencePenalty);
        sink.putInt("connectTimeout", next.connectTimeout);
        sink.putInt("readTimeout", next.readTimeout);
        sink.putBoolean("memoryEnabled", next.memoryEnabled);
    }

    private static void writeMemorySettings(Sink sink, AppSettings next) {
        sink.putBoolean("imeTypingEnabled", next.imeTypingEnabled);
        sink.putBoolean("imeRestoreAfterTyping", next.imeRestoreAfterTyping);
        sink.putBoolean("memoryUseVector", next.memoryUseVector);
        sink.putBoolean("memoryUseLlmExtract", next.memoryUseLlmExtract);
        sink.putBoolean("entityEnabled", next.entityEnabled);
        sink.putFloat("memoryTimeDecay", (float) next.memoryTimeDecay);
        sink.putInt("memoryExtractMaxTokens", next.memoryExtractMaxTokens);
        sink.putFloat("memoryExtractTemperature", (float) next.memoryExtractTemperature);
        sink.putFloat("memoryWeightImportance", (float) next.memoryWeightImportance);
        sink.putFloat("memoryWeightVector", (float) next.memoryWeightVector);
        sink.putFloat("memoryWeightTime", (float) next.memoryWeightTime);
        sink.putString("memoryPinnedNotes", next.memoryPinnedNotes);
        sink.putString("embeddingModel", next.embeddingModel);
        sink.putString("embeddingBaseUrl", next.embeddingBaseUrl);
        sink.putString("embeddingApiKey", next.embeddingApiKey);
        sink.putInt("contextBudgetTokens", next.contextBudgetTokens);
        sink.putInt("memoryStoreBudgetTokens", next.memoryStoreBudgetTokens);
        sink.putInt("shortTermBudgetTokens", next.shortTermBudgetTokens);
        sink.putInt("selfStoreBudgetTokens", next.selfStoreBudgetTokens);
        sink.putInt("memorySearchLimit", next.memorySearchLimit);
        sink.putInt("maxToolIterations", next.maxToolIterations);
        sink.putBoolean("useMemoryTools", next.useMemoryTools);
    }

    private static void writeSearchSettings(Sink sink, AppSettings next) {
        sink.putBoolean("webSearchEnabled", next.webSearchEnabled);
        sink.putString("webSearchApiUrl", next.webSearchApiUrl);
        sink.putString("searchBaseUrl", next.searchBaseUrl);
        sink.putString("searchApiKey", next.searchApiKey);
        sink.putInt("searchCount", next.searchCount);
        sink.putString("searchFreshness", next.searchFreshness);
        sink.putInt("searchMinGapSec", next.searchMinGapSec);
        sink.putInt("searchPerMinute", next.searchPerMinute);
        sink.putString("searchKeyPool", next.searchKeyPool);
        sink.putInt("searchPoolCooldownSec", next.searchPoolCooldownSec);
    }

    private static void writeVisionSettings(Sink sink, AppSettings next) {
        sink.putString("visionBaseUrl", next.visionBaseUrl);
        sink.putString("visionModel", next.visionModel);
        sink.putString("visionApiKey", next.visionApiKey);
        sink.putString("amapApiKey", next.amapApiKey);
        sink.putBoolean("visionUseMainModel", next.visionUseMainModel);
    }

    private static void writeAuxModelSettings(Sink sink, AppSettings next) {
        sink.putBoolean("personaDistillEnabled", next.personaDistillEnabled);
        sink.putString("personaModel", next.personaModel);
        sink.putString("personaBaseUrl", next.personaBaseUrl);
        sink.putString("personaApiKey", next.personaApiKey);
        sink.putBoolean("compactEnabled", next.compactEnabled);
        sink.putString("compactModel", next.compactModel);
        sink.putString("compactBaseUrl", next.compactBaseUrl);
        sink.putString("memoryModel", next.memoryModel);
        sink.putString("memoryBaseUrl", next.memoryBaseUrl);
        sink.putString("memoryApiKey", next.memoryApiKey);
        sink.putInt("memoryIdleSeconds", next.memoryIdleSeconds);
        sink.putInt("personaThinkLevel", next.personaThinkLevel);
        sink.putInt("memoryThinkLevel", next.memoryThinkLevel);
        sink.putInt("compactThinkLevel", next.compactThinkLevel);
        sink.putString("compactApiKey", next.compactApiKey);
        sink.putInt("compactTriggerTokens", next.compactTriggerTokens);
        sink.putInt("personaDistillInterval", next.personaDistillInterval);
    }

    private static void writePersonaSettings(Sink sink, AppSettings next) {
        sink.putString("personaProfile", next.personaProfile);
        sink.putInt("personaDistilledMsgCount", next.personaDistilledMsgCount);
        sink.putLong("personaLastDistillAt", next.personaLastDistillAt);
        sink.putBoolean("voiceprintEnabled", next.voiceprintEnabled);
        sink.putFloat("voiceprintThreshold", (float) next.voiceprintThreshold);
    }
}
