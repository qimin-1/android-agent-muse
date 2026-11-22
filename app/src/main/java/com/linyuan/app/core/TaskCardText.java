package com.linyuan.app.core;

/** 定时任务卡片的标题、正文、状态与删除确认文案。 */
public final class TaskCardText {

    private static final String[] THINK_LEVELS = {"关", "低", "中", "高", "最高"};

    private TaskCardText() { }

    public static String titleFallback() {
        return "定时任务";
    }

    public static String title(String title, boolean enabled) {
        return "⏰ " + (title == null || title.isEmpty() ? titleFallback() : title)
                + (enabled ? "" : AutoReplyText.pausedSuffix());
    }

    public static String promptLine(String prompt) {
        return "要做的事：" + (prompt == null ? "" : prompt);
    }

    public static String statusLine(int runCount, int failCount, boolean onlyIfImportant) {
        return "已执行 " + runCount + " 次"
                + (failCount > 0 ? "　·　连续失败 " + failCount + " 次" : "")
                + (onlyIfImportant ? "　·　仅在有内容时提醒" : "");
    }

    /** 模型为空时显示「全局模型」；thinkLevel < 0 表示不显示思考档位。 */
    public static String modelLine(String model, int thinkLevel) {
        StringBuilder mb = new StringBuilder("🤖 ");
        mb.append(model == null || model.isEmpty() ? "全局模型" : model);
        if (thinkLevel >= 0) {
            mb.append("　·　思考：").append(thinkLevelName(thinkLevel));
        }
        return mb.toString();
    }

    public static String thinkLevelName(int level) {
        return THINK_LEVELS[Math.max(0, Math.min(THINK_LEVELS.length - 1, level))];
    }

    public static String deleteTitle() {
        return "删除这个定时任务？";
    }

    public static String deleteBody(String title, String schedule) {
        return (title == null ? titleFallback() : title) + "\n" + schedule
                + "\n\n删除后不会再执行，无法恢复。";
    }

    public static String nextSuffix(String when) {
        return "　·　下次：" + when;
    }
}