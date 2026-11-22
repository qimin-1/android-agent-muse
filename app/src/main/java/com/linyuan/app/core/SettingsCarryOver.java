package com.linyuan.app.core;

/**
 * 保存设置时那些「页面上没有输入框、只能从内存里搬过去」的字段。
 *
 * <p>这类字段最容易在重建 {@link AppSettings} 时漏掉 —— 项目踩过坑（记忆整理模型、
 * 声纹档案等）。集中在这里，漏没漏一眼就能看出来。
 */
public final class SettingsCarryOver {

    private SettingsCarryOver() { }

    /** 没有编辑框、原样搬运的字段。 */
    public static void carryPlain(AppSettings dst, AppSettings src) {
        dst.memoryPinnedNotes = src.memoryPinnedNotes;

        dst.personaDistillEnabled = src.personaDistillEnabled;
        dst.personaModel = src.personaModel;
        dst.personaBaseUrl = src.personaBaseUrl;
        dst.personaApiKey = src.personaApiKey;
        dst.personaProfile = src.personaProfile;
        dst.personaDistilledMsgCount = src.personaDistilledMsgCount;
        dst.personaLastDistillAt = src.personaLastDistillAt;
        dst.personaDistillInterval = src.personaDistillInterval;
        dst.personaThinkLevel = src.personaThinkLevel;

        dst.compactEnabled = src.compactEnabled;
        dst.compactModel = src.compactModel;
        dst.compactBaseUrl = src.compactBaseUrl;
        dst.compactApiKey = src.compactApiKey;
        dst.compactTriggerTokens = src.compactTriggerTokens;
        dst.compactThinkLevel = src.compactThinkLevel;

        dst.memoryModel = src.memoryModel;
        dst.memoryBaseUrl = src.memoryBaseUrl;
        dst.memoryApiKey = src.memoryApiKey;
        dst.memoryIdleSeconds = src.memoryIdleSeconds;
        dst.memoryThinkLevel = src.memoryThinkLevel;

        dst.voiceprintEnrolled = src.voiceprintEnrolled;
        dst.voiceprintEmbedding = src.voiceprintEmbedding;
    }

    /** 声纹阈值：输入框解析不出数字就沿用原值，解析出来则夹到 0.10–0.95。 */
    public static double voiceprintThreshold(String rawText, double fallback) {
        Double parsed = SettingsValues.tryParseDouble(rawText);
        return parsed == null ? fallback : SettingsValues.clamp(parsed, 0.10, 0.95);
    }
}
