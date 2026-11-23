package com.linyuan.app.tools;

/**
 * 日记工具的校验与回执文案（r588 收口）：三条参数错误、默认标题格式、
 * 追加/新建两条回执与「写入失败」、read 的两条提示。
 */
public final class DiaryToolText {

    private DiaryToolText() {
    }

    public static String actionInvalid() {
        return "action 只能是 save / list / read";
    }

    public static String emptyContent() {
        return "content 是空的 —— 先把用户讲的事整理成一段正文，放进 content 再存";
    }

    public static String defaultTitlePattern() {
        return "yyyy年M月d日";
    }

    public static String appended(String title, int totalChars) {
        return "已接在日记「" + title + "」后面（这篇现在共 " + totalChars + " 字）";
    }

    public static String writeFailed() {
        return "写入失败";
    }

    public static String saved(String title, int chars) {
        return "已存成日记「" + title + "」（" + chars + " 字，文档库 → 日记 里能看到）";
    }

    public static String readNeedsTitle() {
        return "read 要带上标题（先用 list 看看有哪些）";
    }

    public static String missing(String title) {
        return "没有标题正好叫「" + title + "」的日记；先 list 看看标题";
    }
}