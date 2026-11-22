package com.linyuan.app.core;

/** 把带 Markdown/协议标记的模型正文清成适合朗读的纯文本。 */
public final class SpeechText {

    private SpeechText() { }

    public static String cleanForSpeech(String text) {
        if (text == null) return "";
        String t = text;

        int ti = t.indexOf("@@THINKING:");
        if (ti >= 0) t = t.substring(0, ti);
        int di = t.indexOf("@@DOC:");
        if (di >= 0) t = t.substring(0, di);

        t = t.replace("**", "").replace("__", "").replace("~~", "");
        t = t.replaceAll("(?m)^\\s*[#>]+\\s*", "");
        t = t.replaceAll("(?m)^\\s*[-*+]\\s+", "");
        t = t.replaceAll("(?m)^\\s*\\d+[.、)]\\s*", "");
        t = t.replace("`", "").replace("|", "，").replace("---", "，");

        t = t.replaceAll("[（(]", "，").replaceAll("[）)]", "");

        t = t.replace("《", "").replace("》", "");
        t = t.replace("【", "，").replace("】", "，");
        t = t.replace("​", "");

        t = t.replaceAll("…+", "。").replaceAll("\\.{2,}", "。");
        t = t.replaceAll("\\s+", " ").trim();
        return t;
    }
}
