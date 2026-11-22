package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量导入文档的结果汇总与失败原因归类。
 *
 * 以前这些文案和「最多列 3 条失败」的规则内联在 Activity 里，既没法单测，
 * 也和「发送文档」那条链路的措辞不统一。
 */
public final class DocImportSummary {

    /** 失败时最多在 toast 里列几个文件名。 */
    public static final int MAX_LISTED_FAILS = 3;

    private DocImportSummary() {
    }

    /** 单个文档导入失败的原因标签（放进括号里）。 */
    public static String failReason(String message) {
        if (message == null || message.trim().isEmpty()) return "未知原因";
        return message.trim();
    }

    /** 打不开 / 无内容 这类固定原因的标签。 */
    public static String unreadable() {
        return "打不开";
    }

    public static String emptyContent() {
        return "无有效内容";
    }

    /** 一条失败记录：文件名 +（原因）。 */
    public static String failEntry(String title, String reason) {
        String name = title == null || title.trim().isEmpty() ? "未命名文档" : title.trim();
        return name + "（" + failReason(reason) + "）";
    }

    /**
     * 汇总成一句 toast。
     *
     * @param okDocs   成功导入的文档数
     * @param okChunks 成功导入的分块数
     * @param fails    失败记录（已格式化）
     */
    public static String message(int okDocs, int okChunks, List<String> fails) {
        String head = okDocs > 0 ? ("已导入 " + okDocs + " 个文档 / " + okChunks + " 块") : "导入失败";
        if (fails == null || fails.isEmpty()) return head;

        StringBuilder sb = new StringBuilder(head).append("；失败：");
        for (int i = 0; i < Math.min(MAX_LISTED_FAILS, fails.size()); i++) {
            sb.append(fails.get(i)).append("；");
        }
        if (fails.size() > MAX_LISTED_FAILS) {
            sb.append("等 ").append(fails.size()).append(" 个");
        }
        return sb.toString();
    }

    /** 可变累加器：循环里逐个记成功/失败。 */
    public static final class Tally {
        public int okDocs;
        public int okChunks;
        public final List<String> fails = new ArrayList<>();

        public void ok(int chunks) {
            okDocs++;
            okChunks += Math.max(0, chunks);
        }

        public void fail(String title, String reason) {
            fails.add(failEntry(title, reason));
        }

        public String message() {
            return DocImportSummary.message(okDocs, okChunks, fails);
        }
    }
}
