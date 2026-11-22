package com.linyuan.app.core;

/**
 * 模型输出里的内联标记清洗：思考标签、@@TOOLS/@@MEMUSE 等协议行、以及原生工具语法。
 * 纯字符串处理，不依赖 Android。
 */
public final class MarkerStripper {

    private MarkerStripper() { }

    /** 去掉全部标记，只留给用户看的正文（历史消息、气泡、朗读共用）。 */
    public static String stripAll(String content) {
        if (content == null) return "";

        String c = hasThinkingTags(content) ? stripThinkingTags(content) : content;
        c = cutAtMarker(c, "@@THINKING:");
        c = cutAtMarker(c, "@@TOOLS:");
        c = dropMemuseBlock(c);
        c = dropMarkerLine(c, "@@IMG:");
        c = dropMarkerLines(c, "@@IMGMODEL:");
        c = dropMarkerLine(c, "@@DUR:");
        c = dropMarkerLine(c, "@@UPTO:");
        c = dropMarkerLine(c, "@@ERR:");
        c = replaceDocSection(c);
        c = stripFinalMarkers(c);
        c = dropMarkerLines(c, "@@MEMORY:");
        c = stripNativeToolSyntax(c);
        return c.trim();
    }

    /** @@THINKING / @@TOOLS：标记之后的全部内容都不要。 */
    private static String cutAtMarker(String c, String marker) {
        int i = c.indexOf(marker);
        return i >= 0 ? c.substring(0, i) : c;
    }

    /** @@MEMUSE 独占两行（标记行 + 下一行的 id 列表），整块丢掉。 */
    private static String dropMemuseBlock(String c) {
        int mui = c.indexOf("@@MEMUSE:");
        if (mui < 0) return c;
        int lineEnd = c.indexOf('\n', mui);
        if (lineEnd < 0) return c.substring(0, mui);
        int idsEnd = c.indexOf('\n', lineEnd + 1);
        return c.substring(0, mui) + (idsEnd >= 0 ? c.substring(idsEnd) : "");
    }

    /** @@IMG / @@DUR / @@UPTO / @@ERR：只去掉标记所在那一行（保留行尾换行）。 */
    private static String dropMarkerLine(String c, String marker) {
        int i = c.indexOf(marker);
        if (i < 0) return c;
        String before = c.substring(0, i);
        String after = c.substring(i);
        int nl = after.indexOf("\n");
        return nl >= 0 ? before + after.substring(nl) : before;
    }

    /** @@IMGMODEL / @@MEMORY：按行过滤，所有以该标记开头的行整行删除。 */
    private static String dropMarkerLines(String c, String marker) {
        if (!c.contains(marker)) return c;
        StringBuilder out = new StringBuilder();
        for (String ln : c.split("\n", -1)) {
            if (ln.trim().startsWith(marker)) continue;
            if (out.length() > 0) out.append("\n");
            out.append(ln);
        }
        return out.toString();
    }

    /** @@DOC：把标记换成「用户随消息发来的文档」标题 + 正文；没有正文就只留标记前的内容。 */
    private static String replaceDocSection(String c) {
        int doci = c.indexOf("@@DOC:");
        if (doci < 0) return c;
        String before = c.substring(0, doci);
        String after = c.substring(doci + "@@DOC:".length());
        int nl = after.indexOf("\n");
        String docName = (nl >= 0 ? after.substring(0, nl) : after).trim();
        String docBody = (nl >= 0 ? after.substring(nl + 1) : "").trim();
        docBody = docBody.replace("（文档过长已截断）", "").trim();
        if (docBody.isEmpty()) return before;
        StringBuilder sb = new StringBuilder();
        if (!before.trim().isEmpty()) sb.append(before.trim()).append("\n");
        sb.append("【用户随消息发来的文档：").append(docName.isEmpty() ? "文档" : docName).append("】\n");
        sb.append(docBody);
        return sb.toString();
    }

    public static String stripFinalMarkers(String c) {
        if (c == null || c.indexOf("@@FINAL") < 0 && c.indexOf("@@CONFIRM") < 0
                && c.indexOf("@@ERR") < 0) return c;

        return c.replaceAll("@@FINALV?:\\d*", "")
                .replaceAll("@@CONFIRM:?\\d*", "")
                .replaceAll("@@ERR:[^\\n]*", "");
    }

    /** 只去思考标签与最终标记，保留 @@TOOLS / @@DOC 等分段（解析侧要用）。 */
    public static String stripKeepSections(String content) {
        if (content == null) return "";

        String c = stripFinalMarkers(hasThinkingTags(content) ? stripThinkingTags(content) : content);
        return c == null ? "" : c;
    }

    public static boolean hasThinkingTags(String text) {
        if (text == null) return false;
        return text.matches("(?is).*</?(?:think|thinking|reasoning|analysis|thought|scratchpad)\\b[^>]*>.*");
    }

    public static String stripThinkingTags(String text) {
        if (text == null || text.isEmpty()) return text;
        String out = text;

        out = out.replaceAll("(?is)<(?:think|thinking|reasoning|analysis|thought|scratchpad)\\b[^>]*>.*?</(?:think|thinking|reasoning|analysis|thought|scratchpad)>", "");

        out = out.replaceAll("(?i)</(?:think|thinking|reasoning|analysis|thought|scratchpad)\\s*>", "");

        out = out.replaceAll("(?i)<(?:think|thinking|reasoning|analysis|thought|scratchpad)\\b[^>]*>", "");

        while (out.contains("\n\n\n")) out = out.replace("\n\n\n", "\n\n");
        return out;
    }

    public static String stripNativeToolSyntax(String text) {
        if (text == null || text.isEmpty()) return text;
        String out = text;

        if (out.contains("DSML")) {
            out = out.replaceAll("(?s)<\uff5c\uff5cDSML\uff5c\uff5c.*?(?=\n<|$)", "");

            out = out.replaceAll("(?m)^.*\uff5c\uff5cDSML\uff5c\uff5c.*$", "");
        }

        if (out.contains("<tool_call")) {
            out = out.replaceAll("(?s)<tool_calls?>.*?</tool_calls?>", "");

            out = out.replaceAll("(?s)<tool_calls?>.*$", "");
        }

        while (out.contains("\n\n\n")) out = out.replace("\n\n\n", "\n\n");
        return out;
    }
}
