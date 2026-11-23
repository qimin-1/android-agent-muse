package com.linyuan.app.ai;

/**
 * 联网搜索的日志、来源标记、异常与时间范围关键词（r556 收口）。
 *
 * <p>号池加载/兜底日志、websearch 降级原因、LAST_SEARCH_SOURCE 的 pool 标记、
 * 无结果与搜索 API 空响应、freshness 的中文关键词识别都在这里。
 */
public final class AiWebSearchText {

    private AiWebSearchText() {
    }

    public static String poolSources(int userCount, int added, int total) {
        return "搜索池：用户自有 " + userCount + " 个，内置补齐 " + added + " 个 → 共 " + total + " 个";
    }

    public static String poolFallback(int builtinCount) {
        return "searchKeyPool 为空 → 使用内置池 " + builtinCount + " 个密钥";
    }

    public static String poolLoaded(int size, long cooldownSec) {
        return "搜索密钥池已加载 " + size + " 个密钥，冷却 " + cooldownSec + " 秒";
    }

    public static String fallbackLog(String provider, String message) {
        return provider + " 搜索失败，降级 Bing RSS: " + message;
    }

    public static String poolSource(int ready, int total) {
        return "pool(" + ready + "/" + total + " 可用)";
    }

    public static String noResults() {
        return "搜索无结果";
    }

    public static String searchFailed() {
        return "搜索失败";
    }

    public static String apiResultTitle() {
        return "搜索结果";
    }

    public static String apiEmpty() {
        return "搜索 API 未返回内容";
    }

    public static boolean isUnlimited(String value) {
        return "不限".equals(value);
    }

    public static boolean isToday(String value) {
        return value.contains("今天") || value.contains("24小时") || value.contains("一天");
    }

    public static boolean isThisWeek(String value) {
        return value.contains("本周") || value.contains("七天") || value.contains("一周");
    }

    public static boolean isThisMonth(String value) {
        return value.contains("本月") || value.contains("一个月");
    }

    public static boolean isThisYear(String value) {
        return value.contains("今年") || value.contains("一年");
    }
}