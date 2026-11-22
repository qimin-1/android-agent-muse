package com.linyuan.app.core;

/**
 * 「发文档给 AI」时落库的用户消息格式：正文 + `@@DOC:` + 文档名 + 文档内容（+ 截断标记）。
 *
 * 与 {@link MessageContentParts} 的解析方向必须成对：这里写错格式，
 * 气泡上就会把整份文档当正文显示出来。以前格式直接内联在 Activity 里，没有测试。
 */
public final class DocMessageStored {

    /** 用户没写正文时的默认提问。 */
    public static final String DEFAULT_ASK = "帮我看看这份文档";

    /** 截断标记（MessageContentParts 会把它从 docBody 里剔掉）。 */
    public static final String TRUNCATED_NOTE = "（文档过长已截断）";

    private DocMessageStored() {
    }

    /** 正文为空时用默认提问。 */
    public static String askText(String userText) {
        String t = userText == null ? "" : userText.trim();
        return t.isEmpty() ? DEFAULT_ASK : t;
    }

    /** 拼出要入库的完整内容。 */
    public static String build(String askText, String docName, String docContent, boolean truncated) {
        String name = docName == null ? "" : docName.trim();
        String body = docContent == null ? "" : docContent;
        StringBuilder sb = new StringBuilder();
        sb.append(askText == null ? "" : askText.trim());
        sb.append("\n@@DOC:").append(name).append("\n").append(body);
        if (truncated) sb.append("\n").append(TRUNCATED_NOTE);
        return sb.toString();
    }

    /** 从已入库内容里取回文档名与文档正文（解析口径与 MessageContentParts 一致）。 */
    public static final class Parsed {
        public String docName = "";
        public String docBody = "";
    }

    public static Parsed parse(String stored) {
        Parsed p = new Parsed();
        if (stored == null) return p;
        int i = stored.indexOf("@@DOC:");
        if (i < 0) return p;
        String after = stored.substring(i + "@@DOC:".length());
        int nl = after.indexOf('\n');
        p.docName = (nl >= 0 ? after.substring(0, nl) : after).trim();
        p.docBody = (nl >= 0 ? after.substring(nl + 1) : "").trim();
        p.docBody = p.docBody.replace(TRUNCATED_NOTE, "").trim();
        return p;
    }
}
