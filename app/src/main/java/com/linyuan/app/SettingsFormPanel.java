package com.linyuan.app;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.AiWebSearch;
import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AmapHolder;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.SettingsPrefs;
import com.linyuan.app.data.MemoryConsolidator;
import com.linyuan.app.groupchat.ChatNotifier;

/**
 * 设置页表单：绑定控件、回填当前值、读取成 AppSettings、按 key 应用与保存
 * （L-011 从 MainActivity 外提；控件字段仍由 MainActivity 持有，经 {@code a.*} 访问）。
 */
final class SettingsFormPanel {

    private final MainActivity a;
    private final SettingsFormReader reader;

    SettingsFormPanel(MainActivity a) {
        this.a = a;
        this.reader = new SettingsFormReader(a);
    }

    /** 绑一遍设置页的普通字段。 */
    void bindFields() { bindSettingsFields(); }

    /** 把 AppSettings 的当前值刷到控件上。 */
    void bindValues() { bindSettingsValues(); }

    /** 「保存设置」按钮：读表单 → 落库 → 提示。 */
    void save() { saveSettings(); }

    /** 按 key 刷新对应控件。 */
    void sync(String k) { syncSettingsControls(k); }

    private void bindSettingsFields() {
        a.settingsLanguage = null;
        bindChatSettingFields();
        bindMemorySettingFields();
        bindSearchSettingFields();
    }

    private void bindChatSettingFields() {
        a.settingsRate = a.findViewById(R.id.settingsRate);
        a.settingsSystemPrompt = a.findViewById(R.id.settingsSystemPrompt);

        a.settingsSystemPrompt.setVerticalScrollBarEnabled(true);
        a.settingsSystemPrompt.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        a.settingsSystemPrompt.setOnTouchListener((v, ev) -> {
            if (v.canScrollVertically(-1) || v.canScrollVertically(1)) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return false;
        });
        Button expandSp = a.findViewById(R.id.expandSystemPromptButton);
        if (expandSp != null) expandSp.setOnClickListener(v -> a.showSystemPromptFullScreen());
        Button previewSp = a.findViewById(R.id.previewSystemPromptButton);
        if (previewSp != null) previewSp.setOnClickListener(v -> a.showSystemPromptPreview());
        a.settingsTemperature = a.findViewById(R.id.settingsTemperature);
        a.settingsMaxTokens = a.findViewById(R.id.settingsMaxTokens);
        a.settingsTopP = a.findViewById(R.id.settingsTopP);
        a.settingsThinkingSwitch = a.findViewById(R.id.settingsThinkingSwitch);
        a.settingsFrequencyPenalty = a.findViewById(R.id.settingsFrequencyPenalty);
        a.settingsPresencePenalty = a.findViewById(R.id.settingsPresencePenalty);
    }

    private void bindMemorySettingFields() {
        a.settingsMemoryEnabledSwitch = a.findViewById(R.id.settingsMemoryEnabledSwitch);
        a.settingsMemoryUseVectorSwitch = a.findViewById(R.id.settingsMemoryUseVectorSwitch);
        a.settingsMemoryUseLlmExtractSwitch = a.findViewById(R.id.settingsMemoryUseLlmExtractSwitch);
        a.settingsEntityEnabledSwitch = a.findViewById(R.id.settingsEntityEnabledSwitch);
        a.settingsMemoryTimeDecay = a.findViewById(R.id.settingsMemoryTimeDecay);
        a.settingsEmbeddingModel = a.findViewById(R.id.settingsEmbeddingModel);
        a.settingsEmbeddingBaseUrl = a.findViewById(R.id.settingsEmbeddingBaseUrl);
        a.settingsEmbeddingApiKey = a.findViewById(R.id.settingsEmbeddingApiKey);
        a.settingsConnectTimeout = a.findViewById(R.id.settingsConnectTimeout);
        a.settingsReadTimeout = a.findViewById(R.id.settingsReadTimeout);
        a.settingsMemoryExtractMaxTokens = a.findViewById(R.id.settingsMemoryExtractMaxTokens);
        a.settingsMemoryExtractTemperature = a.findViewById(R.id.settingsMemoryExtractTemperature);
        a.settingsMemoryWeightImportance = a.findViewById(R.id.settingsMemoryWeightImportance);
        a.settingsMemoryWeightVector = a.findViewById(R.id.settingsMemoryWeightVector);
        a.settingsMemoryWeightTime = a.findViewById(R.id.settingsMemoryWeightTime);
        a.settingsContextBudgetTokens = a.findViewById(R.id.settingsContextBudgetTokens);
        a.settingsMemoryStoreBudgetTokens = a.findViewById(R.id.settingsMemoryStoreBudgetTokens);
        a.settingsShortTermBudgetTokens = a.findViewById(R.id.settingsShortTermBudgetTokens);

        a.settingsSelfStoreBudgetTokens = a.findViewById(R.id.settingsSelfStoreBudgetTokens);
        a.settingsMemorySearchLimit = a.findViewById(R.id.settingsMemorySearchLimit);
        a.settingsMaxToolIterations = a.findViewById(R.id.settingsMaxToolIterations);
        a.settingsUseMemoryToolsSwitch = a.findViewById(R.id.settingsUseMemoryToolsSwitch);
    }

    private void bindSearchSettingFields() {
        a.settingsWebSearchSwitch = a.findViewById(R.id.settingsWebSearchSwitch);
        a.settingsGroupNotifySwitch = a.findViewById(R.id.settingsGroupNotifySwitch);
        a.settingsChatNotifySwitch = a.findViewById(R.id.settingsChatNotifySwitch);
        a.settingsGroupSoundButton = a.findViewById(R.id.settingsGroupSoundButton);
        a.settingsChatSoundButton = a.findViewById(R.id.settingsChatSoundButton);
        a.settingsGroupSoundTest = a.findViewById(R.id.settingsGroupSoundTest);
        a.settingsChatSoundTest = a.findViewById(R.id.settingsChatSoundTest);
        a.settingsSearchKeyPool = a.findViewById(R.id.settingsSearchKeyPool);
        a.settingsPoolCooldown = a.findViewById(R.id.settingsPoolCooldown);
        a.settingsPoolStatus = a.findViewById(R.id.settingsPoolStatus);
        a.settingsWebSearchApiUrl = a.findViewById(R.id.settingsWebSearchApiUrl);
        a.settingsSearchBaseUrl = a.findViewById(R.id.settingsSearchBaseUrl);
        a.settingsSearchApiKey = a.findViewById(R.id.settingsSearchApiKey);
        a.settingsSearchCount = a.findViewById(R.id.settingsSearchCount);
        a.settingsSearchFreshness = a.findViewById(R.id.settingsSearchFreshness);
        a.settingsSearchMinGap = a.findViewById(R.id.settingsSearchMinGap);
        a.settingsSearchPerMinute = a.findViewById(R.id.settingsSearchPerMinute);
        Button testSearchBtn = a.findViewById(R.id.testSearchServiceButton);
        if (testSearchBtn != null) testSearchBtn.setOnClickListener(v -> testSearchService());
    }

    SettingApply applyChatSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                a.settings.apiKey = v; a.settings.chatApiKey = v;
                ed.putString("apiKey", v).putString("chatApiKey", v);
                return SettingApply.DONE;
            case "model":
                a.settings.model = v; a.settings.chatModel = v;
                ed.putString("model", v).putString("chatModel", v);
                return SettingApply.DONE;
            case "base_url":
                a.settings.baseUrl = v; a.settings.chatBaseUrl = v;
                ed.putString("baseUrl", v).putString("chatBaseUrl", v);
                return SettingApply.DONE;
            case "system_prompt":
                a.settings.systemPrompt = v; ed.putString("systemPrompt", v); return SettingApply.DONE;
            case "max_tokens":
                a.settings.maxTokens = v; ed.putString("maxTokens", v); return SettingApply.DONE;
            case "temperature":
                a.settings.temperature = v; ed.putString("temperature", v); return SettingApply.DONE;
            case "top_p":
                a.settings.topP = v; ed.putString("topP", v); return SettingApply.DONE;
            case "thinking":
                a.settings.enableThinking = a.parseBool(v); ed.putBoolean("enableThinking", a.settings.enableThinking); return SettingApply.DONE;
            case "deep_thinking":
                a.settings.enableDeepThinking = a.parseBool(v); ed.putBoolean("enableDeepThinking", a.settings.enableDeepThinking); return SettingApply.DONE;
            case "voice_rate":
                a.settings.rate = v; ed.putString("rate", v); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    SettingApply applyMemorySetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "memory_enabled":
                a.settings.memoryEnabled = a.parseBool(v); ed.putBoolean("memoryEnabled", a.settings.memoryEnabled); return SettingApply.DONE;
            case "memory_tools":
                a.settings.useMemoryTools = a.parseBool(v); ed.putBoolean("useMemoryTools", a.settings.useMemoryTools); return SettingApply.DONE;
            case "embedding_base_url": a.settings.embeddingBaseUrl = v; ed.putString("embeddingBaseUrl", v); return SettingApply.DONE;
            case "embedding_model": a.settings.embeddingModel = v; ed.putString("embeddingModel", v); return SettingApply.DONE;
            case "embedding_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                a.settings.embeddingApiKey = v; ed.putString("embeddingApiKey", v); return SettingApply.DONE;
            case "embedding_enabled": a.settings.memoryUseVector = a.parseBool(v);
                ed.putBoolean("memoryUseVector", a.settings.memoryUseVector);
                return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    SettingApply applySearchSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "web_search":
                a.settings.webSearchEnabled = a.parseBool(v); ed.putBoolean("webSearchEnabled", a.settings.webSearchEnabled); return SettingApply.DONE;
            case "search_base_url":
                a.settings.searchBaseUrl = v; ed.putString("searchBaseUrl", v);
                try { AiClient.refreshSearchPool(a.settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "search_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                a.settings.searchApiKey = v; ed.putString("searchApiKey", v); return SettingApply.DONE;
            case "search_key_pool":
                a.settings.searchKeyPool = v; ed.putString("searchKeyPool", v);
                try { AiClient.refreshSearchPool(a.settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "search_count": a.settings.searchCount = (int) a.parseNum(v, a.settings.searchCount);
                ed.putInt("searchCount", a.settings.searchCount); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    SettingApply applyMediaSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "image_base_url":
                a.settings.imageGenBaseUrl = v; ed.putString("imageGenBaseUrl", v);
                try { ImageGen.refreshPool(a.settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "image_model":
                if (!ImageGen.MODEL_FAST.equals(v) && !ImageGen.MODEL_PRO.equals(v)) return SettingApply.REJECT;
                a.settings.imageGenModel = v; ed.putString("imageGenModel", v); return SettingApply.DONE;
            case "image_key_pool":
                a.settings.imageGenKeyPool = v; ed.putString("imageGenKeyPool", v);
                try { ImageGen.refreshPool(a.settings); } catch (Throwable ignored) { }
                return SettingApply.DONE;
            case "image_concurrency": a.settings.imageGenConcurrency = (int) a.parseNum(v, a.settings.imageGenConcurrency);
                ed.putInt("imageGenConcurrency", a.settings.imageGenConcurrency); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    SettingApply applyOtherSetting(String k, String v, android.content.SharedPreferences.Editor ed) {
        switch (k) {
            case "amap_api_key":
                if (v.contains("****")) return SettingApply.REJECT;
                a.settings.amapApiKey = v; ed.putString("amapApiKey", v); return SettingApply.DONE;
            default:
                return SettingApply.UNKNOWN;
        }
    }

    private void syncSettingsControls(String k) {
        a.runOnUiThread(() -> {
            try {
                switch (k) {
                    case "api_key": case "model": case "base_url": break;
                    case "system_prompt": if (a.settingsSystemPrompt != null) a.settingsSystemPrompt.setText(a.settings.systemPrompt); break;
                    case "max_tokens": if (a.settingsMaxTokens != null) a.settingsMaxTokens.setText(a.settings.maxTokens); break;
                    case "temperature": if (a.settingsTemperature != null) a.settingsTemperature.setText(a.settings.temperature); break;
                    case "top_p": if (a.settingsTopP != null) a.settingsTopP.setText(a.settings.topP); break;
                    case "thinking": if (a.settingsThinkingSwitch != null) a.settingsThinkingSwitch.setChecked(a.settings.enableThinking); break;
                    case "memory_enabled": if (a.settingsMemoryEnabledSwitch != null) a.settingsMemoryEnabledSwitch.setChecked(a.settings.memoryEnabled); break;
                    case "memory_tools": if (a.settingsUseMemoryToolsSwitch != null) a.settingsUseMemoryToolsSwitch.setChecked(a.settings.useMemoryTools); break;
                    case "web_search": if (a.settingsWebSearchSwitch != null) a.settingsWebSearchSwitch.setChecked(a.settings.webSearchEnabled); break;
                    case "voice_rate": if (a.settingsRate != null) a.settingsRate.setText(a.settings.rate); break;
                    default: break;
                }
            } catch (Exception ignored) { }
        });
    }

    void bumpSearchPerMinuteOnce() {
        final String FLAG = "search_per_minute_bump_v1";
        SharedPreferences sp = a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE);
        if (sp.getBoolean(FLAG, false)) return;
        try {

            if (sp.contains("searchPerMinute") && sp.getInt("searchPerMinute", 0) == 6) {
                sp.edit().putInt("searchPerMinute", 30).apply();
                a.settings.searchPerMinute = 30;
                AiWebSearch.searchPerMinute = 30;
                android.util.Log.i("VC_SEARCH", com.linyuan.app.core.MaintenanceLogText.searchLimitRaised());
            }
            sp.edit().putBoolean(FLAG, true).apply();
        } catch (Exception e) {
            android.util.Log.w("VC_SEARCH", com.linyuan.app.core.MaintenanceLogText.searchLimitRaiseFailed(e.getMessage()));
        }
    }

    private void bindSettingsValues() {
        bindChatSettingsValues();
        bindMemorySettingsValues();
        bindSearchSettingsValues();
        bindAuxSettingsValues();
    }

    private void bindChatSettingsValues() {
        if (a.settingsLanguage != null) a.settingsLanguage.setText(a.settings.language);
        a.settingsRate.setText(a.settings.rate);
        a.settingsSystemPrompt.setText(a.settings.systemPrompt);
        a.settingsTemperature.setText(a.settings.temperature);
        a.settingsMaxTokens.setText(a.settings.maxTokens);
        a.settingsTopP.setText(a.settings.topP);
        a.settingsThinkingSwitch.setChecked(a.settings.enableThinking);
        a.settingsEmbeddingModel.setText(a.settings.embeddingModel);
        a.settingsEmbeddingBaseUrl.setText(a.settings.embeddingBaseUrl);
        a.settingsEmbeddingApiKey.setText(a.settings.embeddingApiKey);
        a.refreshModelButtons();
        a.settingsConnectTimeout.setText(String.valueOf(a.settings.connectTimeout));
        a.settingsReadTimeout.setText(String.valueOf(a.settings.readTimeout));
        a.settingsMemoryExtractMaxTokens.setText(String.valueOf(a.settings.memoryExtractMaxTokens));
        a.settingsMemoryExtractTemperature.setText(String.valueOf(a.settings.memoryExtractTemperature));
        a.settingsMemoryWeightImportance.setText(String.valueOf(a.settings.memoryWeightImportance));
        a.settingsMemoryWeightVector.setText(String.valueOf(a.settings.memoryWeightVector));
        a.settingsMemoryWeightTime.setText(String.valueOf(a.settings.memoryWeightTime));
        a.settingsFrequencyPenalty.setText(String.valueOf(a.settings.frequencyPenalty));
        a.settingsPresencePenalty.setText(String.valueOf(a.settings.presencePenalty));
    }

    private void bindMemorySettingsValues() {
        a.settingsMemoryEnabledSwitch.setChecked(a.settings.memoryEnabled);
        a.settingsMemoryUseVectorSwitch.setChecked(a.settings.memoryUseVector);
        a.settingsMemoryUseLlmExtractSwitch.setChecked(a.settings.memoryUseLlmExtract);
        a.settingsEntityEnabledSwitch.setChecked(a.settings.entityEnabled);
        a.settingsMemoryTimeDecay.setText(String.valueOf(a.settings.memoryTimeDecay));
        a.settingsContextBudgetTokens.setText(String.valueOf(a.settings.contextBudgetTokens));
        a.settingsMemoryStoreBudgetTokens.setText(String.valueOf(a.settings.memoryStoreBudgetTokens));
        a.settingsShortTermBudgetTokens.setText(String.valueOf(a.settings.shortTermBudgetTokens));
        a.settingsMemoryStoreBudgetTokens.setText(String.valueOf(a.longTermBudget()));
        a.settingsSelfStoreBudgetTokens.setText(String.valueOf(a.settings.selfStoreBudgetTokens));
        a.settingsMemorySearchLimit.setText(String.valueOf(a.settings.memorySearchLimit));
        a.settingsMaxToolIterations.setText(String.valueOf(a.settings.maxToolIterations));
        a.settingsUseMemoryToolsSwitch.setChecked(a.settings.useMemoryTools);
    }

    private void bindSearchSettingsValues() {
        a.settingsWebSearchSwitch.setChecked(a.settings.webSearchEnabled);

        {
            android.content.SharedPreferences sp = a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE);
            if (a.settingsGroupNotifySwitch != null) {
                a.settingsGroupNotifySwitch.setChecked(sp.getBoolean(ChatNotifier.KEY_GROUP_ENABLED, false));
            }
            if (a.settingsChatNotifySwitch != null) {
                a.settingsChatNotifySwitch.setChecked(sp.getBoolean(ChatNotifier.KEY_CHAT_ENABLED, false));
            }

            a.workSoundUi().refreshToneButtons();

            a.workSoundUi().buildWorkSoundUi();

            if (a.settingsSearchKeyPool != null) {
                a.settingsSearchKeyPool.setText(a.settings.searchKeyPool == null ? "" : a.settings.searchKeyPool);
            }
            if (a.settingsPoolCooldown != null) {
                a.settingsPoolCooldown.setText(String.valueOf(a.settings.searchPoolCooldownSec));
            }
            AiClient.refreshSearchPool(a.settings);
            try { ImageGen.refreshPool(a.settings); } catch (Throwable ignored) { }
            if (a.settingsPoolStatus != null) {
                int n = AiClient.searchPoolSize();
                a.settingsPoolStatus.setText(n > 0
                        ? com.linyuan.app.core.SettingsFeedbackText.searchPoolActive(
                                n, a.settings.searchPoolCooldownSec)
                        : com.linyuan.app.core.SettingsFeedbackText.searchPoolInactive());
            }
        }
        a.settingsWebSearchApiUrl.setText(a.settings.webSearchApiUrl);
        if (a.settingsSearchBaseUrl != null) a.settingsSearchBaseUrl.setText(a.settings.searchBaseUrl);
        if (a.settingsSearchApiKey != null) a.settingsSearchApiKey.setText(a.settings.searchApiKey);
        if (a.settingsSearchCount != null) a.settingsSearchCount.setText(String.valueOf(a.settings.searchCount));
        if (a.settingsSearchFreshness != null) a.settingsSearchFreshness.setText(a.settings.searchFreshness);
        if (a.settingsSearchMinGap != null) a.settingsSearchMinGap.setText(String.valueOf(a.settings.searchMinGapSec));
        if (a.settingsSearchPerMinute != null) a.settingsSearchPerMinute.setText(String.valueOf(a.settings.searchPerMinute));

    }

    private void bindAuxSettingsValues() {
        a.settingsVisionBaseUrl.setText(a.settings.visionBaseUrl);
        a.settingsVisionModel.setText(a.settings.visionModel);
        a.settingsVisionApiKey.setText(a.settings.visionApiKey);
        if (a.settingsAmapApiKey != null) a.settingsAmapApiKey.setText(a.settings.amapApiKey);
        if (a.settingsVisionUseMain != null) a.settingsVisionUseMain.setChecked(a.settings.visionUseMainModel);

        if (a.vrEnableSwitch != null) a.vrEnableSwitch.setChecked(a.settings.voiceprintEnabled);
        if (a.vrThresholdEdit != null) a.vrThresholdEdit.setText(String.valueOf(a.settings.voiceprintThreshold));
        updateSettingsHint();
    }

    private AppSettings readSettingsFromUi() {
        return reader.readSettings();
    }

    private void saveSettings() {
        AppSettings next = readSettingsFromUi();

        SharedPreferences.Editor editor = a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit();
        SettingsPrefs.write(new SettingsPrefs.Sink() {
            public void putString(String key, String value) { editor.putString(key, value); }

            public void putBoolean(String key, boolean value) { editor.putBoolean(key, value); }

            public void putInt(String key, int value) { editor.putInt(key, value); }

            public void putFloat(String key, float value) { editor.putFloat(key, value); }

            public void putLong(String key, long value) { editor.putLong(key, value); }
        }, next);
        editor.apply();
        a.settings = next;

        if (a.groupChat != null) a.groupChat.setSettings(next);

        // 让自动重试用最新配置（换了记忆模型/密钥后，下一轮重试就按新配置走）。
        try { MemoryConsolidator.get(a, a.db).updateSettings(next); } catch (Throwable ignored) { }

        try {
            AmapHolder.init(a, next.amapApiKey);
            if (a.mapPanel != null) a.mapPanel.setApiKey(next.amapApiKey);
        } catch (Throwable ignored) { }
        a.applyTtsRate();
        applySearchLimitSettings();

        a.syncSingleChatThinking();

        try {
            a.renderAllMessages();

            if (next.chatBaseUrl != null && !next.chatBaseUrl.trim().isEmpty()) {
                ReasoningNegotiator.forget(next.chatBaseUrl, next.chatModel);
            }
        } catch (Exception ignored) { }
        a.toast(com.linyuan.app.core.SettingsFeedbackText.saved());
    }

    private void testSearchService() {
        final String base = a.settingsSearchBaseUrl == null ? "" : a.settingsSearchBaseUrl.getText().toString().trim();
        final String key = a.settingsSearchApiKey == null ? "" : a.settingsSearchApiKey.getText().toString().trim();
        if (key.isEmpty()) {
            a.toast(com.linyuan.app.core.SettingsFeedbackText.needSearchKey());
            return;
        }
        a.toast(com.linyuan.app.core.SettingsFeedbackText.testingSearch());
        a.bgExecute(() -> {
            AppSettings probe = new AppSettings();
            probe.searchBaseUrl = base;
            probe.searchApiKey = key;
            probe.searchCount = 3;
            probe.connectTimeout = a.settings.connectTimeout;
            probe.readTimeout = a.settings.readTimeout;
            String msg;
            try {
                org.json.JSONArray results = AiClient.searchWebPublic(probe, com.linyuan.app.core.SettingsFeedbackText.searchProbeKeyword());
                msg = com.linyuan.app.core.SettingsFeedbackText.searchOk(results.length());
            } catch (Exception e) {
                msg = com.linyuan.app.core.SettingsFeedbackText.searchFailed(e.getMessage());
            }
            final String m = msg;
            a.runOnUiThread(() -> a.toast(m));
        });
    }

    private void updateSettingsHint() {
        a.settingsHint.setText(com.linyuan.app.core.SettingsHintText.build(
                a.settings.visionUseMainModel, a.settings.chatModel, a.settings.model, a.settings.visionModel));
    }

    void applySearchLimitSettings() {

        AiWebSearch.searchMinGapMs = Math.max(0, a.settings.searchMinGapSec) * 1000L;
        AiWebSearch.searchPerMinute = Math.max(0, a.settings.searchPerMinute);

        AiClient.refreshSearchPool(a.settings);
        try { ImageGen.refreshPool(a.settings); } catch (Throwable ignored) { }
    }


    enum SettingApply { DONE, REJECT, UNKNOWN }
}
