package com.linyuan.app.core;

/**
 * 文档导入时的「载入说明」文案与截断：40 万字上限，超出的部分要让专家知道看不见。
 *
 * 说明是**给模型看的**，所以要写清"有 N 字未载入"，否则专家会以为读到了全文。
 */
public final class DocImportNote {

    /** 单份文档最多载入的字数。 */
    public static final int MAX_CHARS = 400000;

    private DocImportNote() {
    }

    public static final class Imported {
        /** 实际交给模型的正文（已截断）。 */
        public String body;
        /** 正文 + 载入说明。 */
        public String withNote;
        /** 原件总字数。 */
        public int rawLength;
        /** 是否被截断。 */
        public boolean truncated;
    }

    public static Imported prepare(String content) {
        Imported r = new Imported();
        String text = content == null ? "" : content;
        r.rawLength = text.length();
        r.truncated = r.rawLength > MAX_CHARS;
        r.body = r.truncated ? text.substring(0, MAX_CHARS) : text;

        StringBuilder sb = new StringBuilder(r.body);
        sb.append("\n── 文档载入说明（系统自动生成，请用户与专家都注意） ──\n");
        sb.append("· 原件共 ").append(r.rawLength).append(" 字\n");
        sb.append("· 实际载入 ").append(r.body.length()).append(" 字\n");
        if (r.truncated) {
            sb.append("· **有 ").append(r.rawLength - r.body.length())
                    .append(" 字未载入**（超出单份文档上限 ")
                    .append(MAX_CHARS / 10000).append(" 万字）\n");
            sb.append("· 结论：专家看不到未被载入的那部分内容，相关判断请基于已载入部分，")
                    .append("或请用户拆分文档后再发。\n");
        } else {
            sb.append("· 未载入 0 字\n");
            sb.append("· 结论：**已完整载入**，专家可见全文。\n");
        }
        r.withNote = sb.toString();
        return r;
    }
}
