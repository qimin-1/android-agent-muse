package com.linyuan.app.core;

/** ＋面板网页链接列表的文案。 */
public final class WebLinkText {

    private WebLinkText() { }

    public static String emptyHint() {
        return "还没有。把你的网页地址发给我，我就加到这里。";
    }

    public static String row(String title) {
        return "\ud83c\udf10 " + title;
    }

    public static String footerHint() {
        return "长按可改名或删除 · 发给助手就能继续加";
    }

    public static String openFailed(String message) {
        return "无法打开链接：" + message;
    }
}