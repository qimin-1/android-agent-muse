package com.linyuan.app.core;

/**
 * 设置读取：第 325 轮从 MainActivity 原样搬出的 loadSettings 集群（聊天 / 记忆 / 搜索 / 辅助四段 + pref）。
 *
 * <p>只依赖五读一写的 {@link Source}，不碰 Android，键名、类型、空串回退与两次旧默认提示词迁移都能在 JVM
 * 单测里钉死。写入侧的对偶类是 {@link SettingsPrefs}（AppSettings → SharedPreferences）。
 *
 * <p>迁移纪律：只有「与发布过的默认值逐字相同」的 systemPrompt 才会被换成新默认；用户自己改过的一个字都
 * 不碰（2026-10-13 用户要求）。
 */
public final class SettingsLoader {

    /** 读取侧的最小接口：五个带默认值的 getter + 一次写回（旧提示词迁移用）。 */
    public interface Source {
        String getString(String key, String fallback);

        boolean getBoolean(String key, boolean fallback);

        int getInt(String key, int fallback);

        float getFloat(String key, float fallback);

        long getLong(String key, long fallback);

        void putString(String key, String value);
    }

    private static final String OLD_DEFAULT_PROMPT_WITH_MEMORY =
            "你是lin渊。回答要自然、口语化、适合朗读，通常1-3句话。回答里不要出现markdown。"
            + "如果用户提到新的重要事实，可以在回答末尾另起一行输出@@MEMORY:事实内容。";

    // 上一版默认提示词：教主对话"直接调用 manage_memory"。v134 起主对话没有这个工具了
    //（记忆统一由整理模型写），全新安装和还在用这版默认值的机器要迁到新默认（2026-10-13）。
    private static final String OLD_DEFAULT_PROMPT_CALLING_MANAGE_MEMORY =
            "你是lin渊。回答要自然、口语化、适合朗读，通常1-3句话。回答里不要出现markdown。"
            + "要记住用户的重要事实、偏好或结论时，直接调用 manage_memory 工具（不要在回复里写任何标记文字）。";

    public static AppSettings load(Source src) {
        AppSettings d = new AppSettings();
        AppSettings result = new AppSettings();
        result.mode = "openai";
        loadChatFields(src, d, result);
        loadMemoryFields(src, d, result);
        loadSearchFields(src, d, result);
        loadAuxFields(src, d, result);

        return result;
    }

    private static void loadChatFields(Source src, AppSettings d, AppSettings result) {
        result.baseUrl = pref(src, "baseUrl", d.baseUrl);
        result.model = pref(src, "model", d.model);
        result.apiKey = pref(src, "apiKey", d.apiKey);
        result.language = pref(src, "language", d.language);
        result.rate = pref(src, "rate", d.rate);
        result.systemPrompt = pref(src, "systemPrompt", d.systemPrompt);

        if (result.systemPrompt != null && result.systemPrompt.equals(OLD_DEFAULT_PROMPT_WITH_MEMORY)) {
            result.systemPrompt = d.systemPrompt;
            src.putString("systemPrompt", result.systemPrompt);
        }
        // v134 起主对话不再自己写记忆（memory 全部由整理模型写）。旧默认提示词还在教它
        // "直接调用 manage_memory"，而那个工具主对话已经没有了 —— 留着这句它要么白试、
        // 要么幻想出一个不存在的工具（用户 2026-10-13 要求：改默认提示词必须做迁移）。
        // 只迁移"与我们发布过的默认值逐字相同"的那些；用户自己改过的个性化提示词绝不碰。
        if (OLD_DEFAULT_PROMPT_CALLING_MANAGE_MEMORY.equals(result.systemPrompt)) {
            result.systemPrompt = d.systemPrompt;
            src.putString("systemPrompt", result.systemPrompt);
        }
        result.temperature = pref(src, "temperature", d.temperature);
        result.maxTokens = pref(src, "maxTokens", d.maxTokens);
        result.topP = pref(src, "topP", d.topP);
        result.enableThinking = src.getBoolean("enableThinking", d.enableThinking);
        result.enableDeepThinking = src.getBoolean("enableDeepThinking", d.enableDeepThinking);

        result.thinkLevel = src.getInt("thinkLevel5", d.thinkLevel);
        result.frequencyPenalty = (double) src.getFloat("frequencyPenalty", (float) d.frequencyPenalty);
        result.presencePenalty = (double) src.getFloat("presencePenalty", (float) d.presencePenalty);
    }

    private static void loadMemoryFields(Source src, AppSettings d, AppSettings result) {
        result.connectTimeout = src.getInt("connectTimeout", d.connectTimeout);
        result.readTimeout = src.getInt("readTimeout", d.readTimeout);
        result.memoryEnabled = src.getBoolean("memoryEnabled", d.memoryEnabled);

        result.imeTypingEnabled = src.getBoolean("imeTypingEnabled", d.imeTypingEnabled);
        result.imeRestoreAfterTyping = src.getBoolean("imeRestoreAfterTyping", d.imeRestoreAfterTyping);
        result.memoryUseVector = src.getBoolean("memoryUseVector", d.memoryUseVector);
        result.memoryUseLlmExtract = src.getBoolean("memoryUseLlmExtract", d.memoryUseLlmExtract);
        result.entityEnabled = src.getBoolean("entityEnabled", d.entityEnabled);
        result.memoryTimeDecay = (double) src.getFloat("memoryTimeDecay", (float) d.memoryTimeDecay);
        result.memoryExtractMaxTokens = src.getInt("memoryExtractMaxTokens", d.memoryExtractMaxTokens);
        result.memoryExtractTemperature = (double) src.getFloat("memoryExtractTemperature", (float) d.memoryExtractTemperature);
        result.memoryWeightImportance = (double) src.getFloat("memoryWeightImportance", (float) d.memoryWeightImportance);
        result.memoryWeightVector = (double) src.getFloat("memoryWeightVector", (float) d.memoryWeightVector);
        result.memoryWeightTime = (double) src.getFloat("memoryWeightTime", (float) d.memoryWeightTime);
        result.contextBudgetTokens = src.getInt("contextBudgetTokens", d.contextBudgetTokens);
        result.memoryStoreBudgetTokens = src.getInt("memoryStoreBudgetTokens", d.memoryStoreBudgetTokens);
        result.shortTermBudgetTokens = src.getInt("shortTermBudgetTokens", d.shortTermBudgetTokens);
        result.selfStoreBudgetTokens = src.getInt("selfStoreBudgetTokens", d.selfStoreBudgetTokens);
        result.memorySearchLimit = src.getInt("memorySearchLimit", d.memorySearchLimit);
        result.maxToolIterations = src.getInt("maxToolIterations", d.maxToolIterations);
        result.useMemoryTools = src.getBoolean("useMemoryTools", d.useMemoryTools);
        result.webSearchEnabled = src.getBoolean("webSearchEnabled", d.webSearchEnabled);
    }

    private static void loadSearchFields(Source src, AppSettings d, AppSettings result) {
        result.webSearchApiUrl = pref(src, "webSearchApiUrl", d.webSearchApiUrl);
        result.searchBaseUrl = pref(src, "searchBaseUrl", d.searchBaseUrl);
        result.searchApiKey = pref(src, "searchApiKey", d.searchApiKey);
        result.searchCount = src.getInt("searchCount", d.searchCount);
        result.searchFreshness = pref(src, "searchFreshness", d.searchFreshness);
        result.searchMinGapSec = src.getInt("searchMinGapSec", d.searchMinGapSec);
        result.searchKeyPool = pref(src, "searchKeyPool", d.searchKeyPool);
        result.searchPoolCooldownSec = src.getInt("searchPoolCooldownSec", d.searchPoolCooldownSec);
        result.searchPerMinute = src.getInt("searchPerMinute", d.searchPerMinute);
    }

    private static void loadAuxFields(Source src, AppSettings d, AppSettings result) {
        result.memoryPinnedNotes = pref(src, "memoryPinnedNotes", d.memoryPinnedNotes);
        result.embeddingModel = pref(src, "embeddingModel", d.embeddingModel);
        result.embeddingBaseUrl = pref(src, "embeddingBaseUrl", d.embeddingBaseUrl);
        result.embeddingApiKey = pref(src, "embeddingApiKey", d.embeddingApiKey);
        result.chatBaseUrl = pref(src, "chatBaseUrl", d.chatBaseUrl);
        result.chatModel = pref(src, "chatModel", d.chatModel);
        result.chatApiKey = pref(src, "chatApiKey", d.chatApiKey);



        result.visionBaseUrl = pref(src, "visionBaseUrl", d.visionBaseUrl);
        result.visionModel = pref(src, "visionModel", d.visionModel);
        result.visionApiKey = pref(src, "visionApiKey", d.visionApiKey);
        result.visionUseMainModel = src.getBoolean("visionUseMainModel", d.visionUseMainModel);
        result.personaDistillEnabled = src.getBoolean("personaDistillEnabled", d.personaDistillEnabled);
        result.personaModel = pref(src, "personaModel", d.personaModel);
        result.personaBaseUrl = pref(src, "personaBaseUrl", d.personaBaseUrl);
        result.personaApiKey = pref(src, "personaApiKey", d.personaApiKey);
        result.compactEnabled = src.getBoolean("compactEnabled", d.compactEnabled);
        result.compactModel = pref(src, "compactModel", d.compactModel);
        result.compactBaseUrl = pref(src, "compactBaseUrl", d.compactBaseUrl);
        result.memoryModel = pref(src, "memoryModel", d.memoryModel);
        result.memoryBaseUrl = pref(src, "memoryBaseUrl", d.memoryBaseUrl);
        result.memoryApiKey = pref(src, "memoryApiKey", d.memoryApiKey);
        result.memoryIdleSeconds = src.getInt("memoryIdleSeconds", d.memoryIdleSeconds);
        result.personaThinkLevel = src.getInt("personaThinkLevel", d.personaThinkLevel);
        result.memoryThinkLevel = src.getInt("memoryThinkLevel", d.memoryThinkLevel);
        result.compactThinkLevel = src.getInt("compactThinkLevel", d.compactThinkLevel);
        result.compactApiKey = pref(src, "compactApiKey", d.compactApiKey);
        result.compactTriggerTokens = src.getInt("compactTriggerTokens", d.compactTriggerTokens);
        result.personaDistillInterval = src.getInt("personaDistillInterval", d.personaDistillInterval);
        result.personaProfile = pref(src, "personaProfile", d.personaProfile);
        result.personaDistilledMsgCount = src.getInt("personaDistilledMsgCount", d.personaDistilledMsgCount);
        result.personaLastDistillAt = src.getLong("personaLastDistillAt", d.personaLastDistillAt);
        result.voiceprintEnabled = src.getBoolean("voiceprintEnabled", d.voiceprintEnabled);
        result.voiceprintThreshold = (double) src.getFloat("voiceprintThreshold", (float) d.voiceprintThreshold);

        if (result.voiceprintThreshold < 0.10) result.voiceprintThreshold = 0.10;
        result.voiceprintEnrolled = src.getBoolean("voiceprintEnrolled", d.voiceprintEnrolled);
        result.voiceprintEmbedding = pref(src, "voiceprintEmbedding", d.voiceprintEmbedding);

        result.amapApiKey = pref(src, "amapApiKey", d.amapApiKey);
    }

    private static String pref(Source src, String key, String fallback) {
        String value = src.getString(key, "");
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
