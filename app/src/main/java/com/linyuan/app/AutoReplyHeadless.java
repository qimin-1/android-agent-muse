package com.linyuan.app;

import android.content.Context;

import com.linyuan.app.core.AppSettings;

/** 无界面读取设置（V3-018 从 AutoReplyService 外提，键名与默认值逐字不变）。 */
final class AutoReplyHeadless {

    private AutoReplyHeadless() { }

static AppSettings load(Context ctx) {
        android.content.SharedPreferences sp =
                ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        AppSettings s = new AppSettings();

        s.mode = "openai";
        s.baseUrl = spString(sp, "baseUrl", s.baseUrl);
        s.model = spString(sp, "model", s.model);
        s.apiKey = spString(sp, "apiKey", s.apiKey);
        s.systemPrompt = spString(sp, "systemPrompt", s.systemPrompt);
        s.temperature = spString(sp, "temperature", s.temperature);
        s.maxTokens = spString(sp, "maxTokens", s.maxTokens);
        s.topP = spString(sp, "topP", s.topP);
        s.connectTimeout = sp.getInt("connectTimeout", s.connectTimeout);
        s.readTimeout = sp.getInt("readTimeout", s.readTimeout);
        s.maxToolIterations = sp.getInt("maxToolIterations", s.maxToolIterations);

        s.chatBaseUrl = spString(sp, "chatBaseUrl", s.chatBaseUrl);
        s.chatModel = spString(sp, "chatModel", s.chatModel);
        s.chatApiKey = spString(sp, "chatApiKey", s.chatApiKey);

        s.enableThinking = sp.getBoolean("enableThinking", s.enableThinking);
        s.enableDeepThinking = sp.getBoolean("enableDeepThinking", s.enableDeepThinking);
        s.thinkLevel = sp.getInt("thinkLevel5", s.thinkLevel);

        s.memoryEnabled = sp.getBoolean("memoryEnabled", s.memoryEnabled);
        s.entityEnabled = sp.getBoolean("entityEnabled", s.entityEnabled);
        s.memoryStoreBudgetTokens = sp.getInt("memoryStoreBudgetTokens", s.memoryStoreBudgetTokens);
        s.selfStoreBudgetTokens = sp.getInt("selfStoreBudgetTokens", s.selfStoreBudgetTokens);

        s.imeTypingEnabled = sp.getBoolean("imeTypingEnabled", s.imeTypingEnabled);
        s.imeRestoreAfterTyping = sp.getBoolean("imeRestoreAfterTyping", s.imeRestoreAfterTyping);

        s.visionUseMainModel = sp.getBoolean("visionUseMainModel", s.visionUseMainModel);
        s.visionBaseUrl = spString(sp, "visionBaseUrl", s.visionBaseUrl);
        s.visionModel = spString(sp, "visionModel", s.visionModel);
        s.visionApiKey = spString(sp, "visionApiKey", s.visionApiKey);

        s.embeddingModel = spString(sp, "embeddingModel", s.embeddingModel);
        s.embeddingBaseUrl = spString(sp, "embeddingBaseUrl", s.embeddingBaseUrl);
        s.embeddingApiKey = spString(sp, "embeddingApiKey", s.embeddingApiKey);
        s.memoryUseVector = sp.getBoolean("memoryUseVector", s.memoryUseVector);

        s.webSearchEnabled = sp.getBoolean("webSearchEnabled", s.webSearchEnabled);
        s.useMemoryTools = sp.getBoolean("useMemoryTools", s.useMemoryTools);
        // 工具轮数：磁盘是唯一事实来源，每轮都重新读（同 C19：改完不必重启）
        int iters = sp.getInt("maxToolIterations", s.maxToolIterations);
        s.maxToolIterations = iters > 0 ? iters : 500;
        return s;
    }

    private static String spString(android.content.SharedPreferences sp, String key, String fallback) {
        String v = sp.getString(key, "");
        return (v == null || v.trim().isEmpty()) ? fallback : v;
    }
}
