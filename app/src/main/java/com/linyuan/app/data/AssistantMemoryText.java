package com.linyuan.app.data;

/**
 * 助手记忆六个分区的显示名、筛选标签、迁移用分类与迁移日志（r566 收口）。
 *
 * <p>标签值（「🗂 序」等）被 MemoryPanel 用作条目 tag，「助手·序」等用于分区标题；
 * 迁移时的「偏好/经验」分类与三条迁移日志也在这里；改字只改一处。
 */
public final class AssistantMemoryText {

    private AssistantMemoryText() {
    }

    public static String labelOrder() {
        return "助手·序";
    }

    public static String labelEpisode() {
        return "助手·事";
    }

    public static String labelJudge() {
        return "助手·判";
    }

    public static String labelSelf() {
        return "助手·自述";
    }

    public static String labelProfile() {
        return "助手·画像";
    }

    public static String labelNotes() {
        return "助手·笔记";
    }

    public static String labelFallback() {
        return "助手记忆";
    }

    public static String tagOrder() {
        return "🗂 序";
    }

    public static String tagEpisode() {
        return "📋 事";
    }

    public static String tagJudge() {
        return "⚖️ 判";
    }

    public static String tagSelf() {
        return "🪞 自述";
    }

    public static String tagProfile() {
        return "👤 画像";
    }

    public static String tagNotes() {
        return "📒 笔记";
    }

    public static String categoryPreference() {
        return "偏好";
    }

    public static String categoryExperience() {
        return "经验";
    }

    public static String migrated(int moved) {
        return "记忆分区迁移：画像/笔记 → 序，共 " + moved + " 条";
    }

    public static String migrateFailed(Object error) {
        return "记忆分区迁移失败: " + error;
    }

    public static String moveFailed(String from, String to, Object error) {
        return "迁移 " + from + " → " + to + " 失败: " + error;
    }
}