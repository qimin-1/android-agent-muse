package com.linyuan.app;

/**
 * 长期记忆注入自检的日志文案（r567 收口）。
 *
 * <p>debug 限制、失败日志、四个分段标题、缺失/命中/总长、向量覆盖率、
 * 默认查询词与查询结果/失败都在这里；改字只改一处。
 */
public final class MemorySelfTestText {

    private MemorySelfTestText() {
    }

    public static String debugOnly() {
        return "自检只在 debug 构建可用，已忽略";
    }

    public static String failed(Object error) {
        return "自检失败: " + error;
    }

    public static String header() {
        return "===== 长期记忆注入自检 =====";
    }

    public static String searchHeader() {
        return "---- search_memory 实测 ----";
    }

    public static String previewHeader() {
        return "---- 前 1500 字 ----\n";
    }

    /** 注入结果里的分段标题，顺序即输出顺序；「【知识库片段」不带右括号是刻意保留的前缀匹配。 */
    public static String[] sectionTitles() {
        return new String[]{"【长期记忆】", "【你自己的笔记】",
                "【实体记忆（你认识的人 / 地点 / 项目等）】", "【知识库片段"};
    }

    public static String missingSection(String title) {
        return "✗ 没注入 " + title;
    }

    public static String sectionFound(String title, int lines, int chars) {
        return "✔ " + title + " → **" + lines + " 条**，" + chars + " 字符";
    }

    public static String totalLength(int chars) {
        return "总长度=" + chars + " 字符";
    }

    public static String vectorCoverage(int withVector, int total) {
        return "记忆向量覆盖率： " + withVector + "/" + total;
    }

    public static String coverageFailed(Object error) {
        return "统计覆盖率失败: " + error;
    }

    public static String[] defaultQueries() {
        return new String[]{"用户", "手机"};
    }

    public static String queryResult(String query, long millis, String result) {
        return "查「" + query + "」→ " + millis + "ms："
                + (result.length() > 700 ? result.substring(0, 700) + "…" : result);
    }

    public static String queryFailed(String query, Object error) {
        return "查「" + query + "」失败: " + error;
    }
}