package com.linyuan.app;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.SettingsCarryOver;
import com.linyuan.app.core.SettingsForm;
import com.linyuan.app.core.SettingsValues;
import com.linyuan.app.groupchat.ChatNotifier;

/** 设置页表单 → AppSettings 的读取（V3-019 从 SettingsFormPanel 外提，默认值与搬运清单不变）。 */
final class SettingsFormReader {

    private final MainActivity a;

    SettingsFormReader(MainActivity a) {
        this.a = a;
    }

    AppSettings readSettings() {
        String mode = "openai";
        String base = SettingsForm.baseUrlOr(a.settings.baseUrl, AiClient.defaultBaseUrl(mode));
        AppSettings next = new AppSettings();
        next.mode = mode;
        next.baseUrl = base;
        next.model = a.settings.model == null ? "" : a.settings.model.trim();
        next.apiKey = a.settings.apiKey == null ? "" : a.settings.apiKey.trim();

        next.chatBaseUrl = base;
        next.chatModel = next.model;
        next.chatApiKey = next.apiKey;

        readChatFields(next);
        readMemoryFields(next);
        readSearchFields(next);
        readAuxModelFields(next);
        return next;
    }

    private void readChatFields(AppSettings next) {
        if (a.settingsLanguage != null) {
            next.language = SettingsForm.languageOr(a.settingsLanguage.getText().toString(),
                    a.settings.language);
        } else {
            next.language = a.settings.language;
            if (next.language.isEmpty()) {
                next.language = "zh-CN";
            }
        }
        next.rate = SettingsForm.rateOr(a.settingsRate.getText().toString());
        next.systemPrompt = a.settingsSystemPrompt.getText().toString().trim();
        next.temperature = a.settingsTemperature.getText().toString().trim();
        next.maxTokens = a.settingsMaxTokens.getText().toString().trim();
        next.topP = a.settingsTopP.getText().toString().trim();
        next.enableThinking = a.settingsThinkingSwitch.isChecked();

        {
            // 深度思考开关已删除（用户 2026-10-14）：思考档位就是唯一真相，
            // enableThinking / enableDeepThinking 两个布尔位由档位推导，不再各自成开关。
            int stored = ReasoningNegotiator.clampLevel(a.getSharedPreferences(
                    MainActivity.PREFS, android.content.Context.MODE_PRIVATE)
                    .getInt("thinkLevel5", a.thinkLevel));
            SettingsForm.ThinkingChoice thinking = SettingsForm.thinkingLevel(next.enableThinking,
                    stored, ReasoningNegotiator.LEVEL_OFF, ReasoningNegotiator.LEVEL_MEDIUM,
                    ReasoningNegotiator.LEVEL_HIGH);
            next.thinkLevel = thinking.level;
            next.enableDeepThinking = thinking.deep;

            a.thinkLevel = next.thinkLevel;
            a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                    .putInt("thinkLevel5", next.thinkLevel).apply();
        }
        next.frequencyPenalty = SettingsValues.parseDoubleOr(
                a.settingsFrequencyPenalty.getText().toString(), 0);
        next.presencePenalty = SettingsValues.parseDoubleOr(
                a.settingsPresencePenalty.getText().toString(), 0);

        next.connectTimeout = SettingsValues.parsePositiveOrCap(
                a.settingsConnectTimeout.getText().toString(), 20000, 120000);
        next.readTimeout = SettingsValues.parsePositiveOrCap(
                a.settingsReadTimeout.getText().toString(), 120000, 600000);
    }

    private void readMemoryFields(AppSettings next) {
        next.memoryEnabled = a.settingsMemoryEnabledSwitch.isChecked();
        next.memoryUseVector = a.settingsMemoryUseVectorSwitch.isChecked();
        next.memoryUseLlmExtract = a.settingsMemoryUseLlmExtractSwitch.isChecked();
        next.entityEnabled = a.settingsEntityEnabledSwitch.isChecked();
        next.memoryTimeDecay = SettingsValues.parseDoubleOr(
                a.settingsMemoryTimeDecay.getText().toString(), 0.9);
        // 输出额度默认 11 万（用户 2026-10-18 定）。原来这里兜底成 2000，
        // 配合思考档位一开，正文会被思考吃光、交不出 JSON，整理必然失败。
        next.memoryExtractMaxTokens = SettingsValues.parseIntOr(
                a.settingsMemoryExtractMaxTokens.getText().toString(), 110000);
        next.memoryExtractTemperature = SettingsValues.parseDoubleOr(
                a.settingsMemoryExtractTemperature.getText().toString(), 0.1);
        next.memoryWeightImportance = SettingsValues.parseDoubleOr(
                a.settingsMemoryWeightImportance.getText().toString(), 0.3);
        next.memoryWeightVector = SettingsValues.parseDoubleOr(
                a.settingsMemoryWeightVector.getText().toString(), 0.5);
        next.memoryWeightTime = SettingsValues.parseDoubleOr(
                a.settingsMemoryWeightTime.getText().toString(), 0.2);

        next.contextBudgetTokens = SettingsValues.parsePositiveOrCap(
                a.settingsContextBudgetTokens.getText().toString(), 1000000, 1000000);
        next.memoryStoreBudgetTokens = SettingsValues.parsePositiveOrCap(
                a.settingsMemoryStoreBudgetTokens.getText().toString(), 350000, 1000000);
        next.shortTermBudgetTokens = SettingsValues.parsePositiveOrCap(
                a.settingsShortTermBudgetTokens.getText().toString(), 300000, 1000000);
        next.selfStoreBudgetTokens = SettingsValues.parsePositiveOrCap(
                a.settingsSelfStoreBudgetTokens.getText().toString(), 100000, 1000000);
        next.memorySearchLimit = SettingsValues.parseIntOr(
                a.settingsMemorySearchLimit.getText().toString(), 20);
        next.maxToolIterations = SettingsValues.parseIntOr(
                a.settingsMaxToolIterations.getText().toString(), 500);
        next.useMemoryTools = a.settingsUseMemoryToolsSwitch.isChecked();
        next.webSearchEnabled = a.settingsWebSearchSwitch.isChecked();
    }

    private void readSearchFields(AppSettings next) {
        {
            android.content.SharedPreferences sp = a.getSharedPreferences(
                    MainActivity.PREFS, android.content.Context.MODE_PRIVATE);
            sp.edit()
                    .putBoolean(ChatNotifier.KEY_GROUP_ENABLED,
                            a.settingsGroupNotifySwitch != null
                                    && a.settingsGroupNotifySwitch.isChecked())
                    .putBoolean(ChatNotifier.KEY_CHAT_ENABLED,
                            a.settingsChatNotifySwitch != null
                                    && a.settingsChatNotifySwitch.isChecked())
                    .apply();
        }
        next.webSearchApiUrl = a.settingsWebSearchApiUrl.getText().toString().trim();

        next.searchBaseUrl = a.settingsSearchBaseUrl == null ? a.settings.searchBaseUrl
                : a.settingsSearchBaseUrl.getText().toString().trim();
        next.searchApiKey = a.settingsSearchApiKey == null ? a.settings.searchApiKey
                : a.settingsSearchApiKey.getText().toString().trim();

        if (a.settingsSearchKeyPool != null) {
            next.searchKeyPool = a.settingsSearchKeyPool.getText().toString().trim();
        }
        if (a.settingsPoolCooldown != null) {
            next.searchPoolCooldownSec = SettingsForm.poolCooldownSec(
                    a.settingsPoolCooldown.getText().toString());
        }
        AiClient.refreshSearchPool(next);
        try {
            ImageGen.refreshPool(next);
        } catch (Throwable ignored) {
            /* 图片池刷新失败不影响保存 */
        }
        if (a.settingsSearchCount != null) {
            next.searchCount = SettingsValues.parsePositiveOr(
                    a.settingsSearchCount.getText().toString(), 20);
        }
        next.searchFreshness = a.settingsSearchFreshness == null ? a.settings.searchFreshness
                : a.settingsSearchFreshness.getText().toString().trim();
        if (a.settingsSearchMinGap != null) {
            next.searchMinGapSec = SettingsForm.searchMinGapSec(
                    a.settingsSearchMinGap.getText().toString(), a.settings.searchMinGapSec);
        }
        if (a.settingsSearchPerMinute != null) {
            next.searchPerMinute = SettingsForm.searchPerMinute(
                    a.settingsSearchPerMinute.getText().toString(), a.settings.searchPerMinute);
        }
    }

    private void readAuxModelFields(AppSettings next) {
        next.embeddingModel = a.settingsEmbeddingModel.getText().toString().trim();
        next.embeddingBaseUrl = a.settingsEmbeddingBaseUrl.getText().toString().trim();
        next.embeddingApiKey = a.settingsEmbeddingApiKey.getText().toString().trim();

        next.visionBaseUrl = SettingsForm.visionBaseUrlOr(
                a.settingsVisionBaseUrl.getText().toString());
        next.visionModel = a.settingsVisionModel.getText().toString().trim();
        next.visionApiKey = a.settingsVisionApiKey.getText().toString().trim();
        next.visionUseMainModel = a.settingsVisionUseMain != null
                && a.settingsVisionUseMain.isChecked();

        // 记忆整理模型/自我蒸馏/压缩/声纹档案这些字段页面上没有输入框，
        // 重建对象时必须原样搬过去（项目踩过漏搬的坑），统一在 SettingsCarryOver。
        SettingsCarryOver.carryPlain(next, a.settings);
        next.voiceprintEnabled = a.vrEnableSwitch != null && a.vrEnableSwitch.isChecked();
        next.voiceprintThreshold = SettingsCarryOver
                .voiceprintThreshold(a.vrThresholdEdit.getText().toString(),
                        a.settings.voiceprintThreshold);
    }
}