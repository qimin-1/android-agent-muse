package com.linyuan.app.core;

/**
 * 设置页输入框的数值解析与兜底。
 *
 * <p>这里只回答「这串字解析出来是多少、越界怎么收」，不碰界面也不碰偏好存储；
 * 语义与原先散在 {@code saveSettings()} 里的 try/catch 一一对应：
 * 解析失败用默认值，非正数用默认值，超过上限按上限。
 */
public final class SettingsValues {

    private SettingsValues() { }

    public static Integer tryParseInt(String raw) {
        if (raw == null) return null;
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    public static Double tryParseDouble(String raw) {
        if (raw == null) return null;
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** 解析失败用默认值；数值本身不设限。 */
    public static int parseIntOr(String raw, int def) {
        Integer v = tryParseInt(raw);
        return v == null ? def : v;
    }

    /** 解析失败或非正数都用默认值。 */
    public static int parsePositiveOr(String raw, int def) {
        Integer v = tryParseInt(raw);
        return v == null || v <= 0 ? def : v;
    }

    /** 解析失败或非正数用默认值；正数超过上限按上限。 */
    public static int parsePositiveOrCap(String raw, int def, int cap) {
        Integer v = tryParseInt(raw);
        if (v == null || v <= 0) return def;
        return Math.min(v, cap);
    }

    /** 解析失败用默认值。 */
    public static double parseDoubleOr(String raw, double def) {
        Double v = tryParseDouble(raw);
        return v == null ? def : v;
    }

    /** 布尔文本：true / 1 / 开 / 是 为真，其余（含 null）为假；不 trim。 */
    public static boolean parseBool(String raw) {
        return "true".equalsIgnoreCase(raw) || "1".equals(raw)
                || "开".equals(raw) || "是".equals(raw);
    }

    /** 长整数：去首尾空白后解析，失败（含 null、空串、溢出）用默认值。 */
    public static long parseLongOr(String raw, long def) {
        try {
            return Long.parseLong(raw.trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    public static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
