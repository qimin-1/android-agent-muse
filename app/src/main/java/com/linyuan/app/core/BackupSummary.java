package com.linyuan.app.core;

/**
 * 整库备份 / 恢复的结果文案。
 *
 * 计数数组是 {@code int[]}，下标顺序由导出实现决定；以前文案直接把下标写死在字符串里，
 * 一旦导出顺序变了，文案就会张冠李戴且没有任何提示。这里把「下标 → 名称」固定在一处。
 */
public final class BackupSummary {

    /** 与导出/恢复返回的数组下标一一对应。 */
    public static final String[] LABELS = {
            "记忆", "知识", "对话", "文档", "档案", "档案归档", "日记", "网页"
    };

    private BackupSummary() {
    }

    /** 备份成功文案；counts 长度不足时只列已有的部分，不抛异常。 */
    public static String exportMessage(int[] counts) {
        if (counts == null || counts.length == 0) return "已备份";
        StringBuilder sb = new StringBuilder("已备份：");
        int n = Math.min(LABELS.length, counts.length);
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(LABELS[i]).append(" ").append(counts[i]);
        }
        sb.append(" —— 文件存在你刚选的位置，可直接拷去电脑/硬盘");
        return sb.toString();
    }

    /** 恢复成功文案；额外带「跳过已存在 / 失败」两个尾部计数。 */
    public static String restoreMessage(int[] counts) {
        if (counts == null || counts.length == 0) return "已恢复";
        StringBuilder sb = new StringBuilder("已恢复：");
        int n = Math.min(LABELS.length, counts.length);
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(LABELS[i]).append(" ").append(counts[i]);
        }
        if (counts.length >= 10) {
            sb.append("（跳过已存在 ").append(counts[8]).append("，失败 ").append(counts[9]).append("）");
        }
        return sb.toString();
    }
}
