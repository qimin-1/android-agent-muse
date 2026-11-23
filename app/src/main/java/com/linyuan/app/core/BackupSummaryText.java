package com.linyuan.app.core;

/**
 * 整库备份 / 恢复的结果文案（r582 收口）：八张表的显示名、两段首尾句与尾部计数。
 *
 * <p>计数数组的下标顺序仍由导出实现决定；这里只维护「下标 → 名称」的字面量，
 * {@link BackupSummary#LABELS} 依旧对外暴露同一份数组。
 */
public final class BackupSummaryText {

    private BackupSummaryText() {
    }

    public static String[] labels() {
        return new String[]{"记忆", "知识", "对话", "文档", "档案", "档案归档", "日记", "网页"};
    }

    public static String exportedPlain() {
        return "已备份";
    }

    public static String exportedHead() {
        return "已备份：";
    }

    public static String exportedHint() {
        return " —— 文件存在你刚选的位置，可直接拷去电脑/硬盘";
    }

    public static String restoredPlain() {
        return "已恢复";
    }

    public static String restoredHead() {
        return "已恢复：";
    }

    public static String skippedAndFailed(int skipped, int failed) {
        return "（跳过已存在 " + skipped + "，失败 " + failed + "）";
    }
}