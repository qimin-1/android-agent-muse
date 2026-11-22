package com.linyuan.app.core;

/**
 * 设置页「输入框里的整串字 → 字段值」的纯规则：只管默认值与裁剪，不碰界面、不碰存储。
 *
 * <p>语义与原先写死在 {@code readSettingsFromUi()} 里的三元表达式/if 一一对应：
 * 空串沿用旧值或回落到内置默认值，解析失败沿用旧值，越界按上限收。
 */
public final class SettingsForm {

    private SettingsForm() { }

    /** 文本为空则沿用旧值；否则用去掉首尾空白的新值。 */
    public static String textOr(String raw, String fallback) {
        if (raw == null) return fallback;
        String v = raw.trim();
        return v.isEmpty() ? fallback : v;
    }

    /** 基础地址：空串回落到服务商默认地址。 */
    public static String baseUrlOr(String raw, String defaultBaseUrl) {
        String v = raw == null ? "" : raw.trim();
        return v.isEmpty() ? defaultBaseUrl : v;
    }

    /** 语言：空串沿用旧值；旧值也为空时用 zh-CN。 */
    public static String languageOr(String raw, String fallback) {
        String v = textOr(raw, fallback);
        return v == null || v.isEmpty() ? "zh-CN" : v;
    }

    /** 语速：空串回落到 1.0。 */
    public static String rateOr(String raw) {
        String v = raw == null ? "" : raw.trim();
        return v.isEmpty() ? "1.0" : v;
    }

    /** 搜索最小间隔（秒）：解析失败沿用旧值；非正数归零；正数上限 120 秒。 */
    public static int searchMinGapSec(String raw, int fallback) {
        Integer v = SettingsValues.tryParseInt(raw);
        if (v == null) return fallback;
        return v <= 0 ? 0 : Math.min(v, 120);
    }

    /** 每分钟搜索次数：解析失败沿用旧值；非正数归零；正数上限 60 次。 */
    public static int searchPerMinute(String raw, int fallback) {
        Integer v = SettingsValues.tryParseInt(raw);
        if (v == null) return fallback;
        return v <= 0 ? 0 : Math.min(v, 60);
    }

    /** 密钥池冷却（秒）：解析失败给 1；负数归 1；0 原样保留。 */
    public static int poolCooldownSec(String raw) {
        int v = SettingsValues.parseIntOr(raw, 1);
        return v < 0 ? 1 : v;
    }

    /** 视觉服务地址：空串回落到内置地址。 */
    public static String visionBaseUrlOr(String raw) {
        String v = raw == null ? "" : raw.trim();
        return v.isEmpty() ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : v;
    }

    /** 思考档位的推导结果：档位值 + 是否算深度思考。 */
    public static final class ThinkingChoice {
        public final int level;
        public final boolean deep;

        ThinkingChoice(int level, boolean deep) {
            this.level = level;
            this.deep = deep;
        }
    }

    /**
     * 由「深度思考开关 + 已存档位」推导本轮档位。
     * 开关关掉即 OFF；开着时沿用已存档位，已存为 OFF 则回中档。
     */
    public static ThinkingChoice thinkingLevel(boolean enabled, int storedLevel,
                                               int offLevel, int mediumLevel, int highLevel) {
        int level = enabled ? (storedLevel == offLevel ? mediumLevel : storedLevel) : offLevel;
        return new ThinkingChoice(level, level >= highLevel);
    }
}
