package com.linyuan.app.tools;

/**
 * 内置浏览器 8 个工具的回复、提示与错误文案（r560 收口）。
 *
 * <p>「还没打开过网页」有长短两式（back 不带后缀），读正文的 loading/成功两种 note、
 * 点文字/列链接/输入/后退/关闭的说明都在这里；改字只改一处。
 */
public final class BrowserToolText {

    private BrowserToolText() {
    }

    public static String unknownTool() {
        return "未知浏览器工具";
    }

    public static String urlRequired() {
        return "url 不能为空";
    }

    public static String queryRequired() {
        return "query 不能为空";
    }

    public static String noPage() {
        return "内置浏览器还没打开过网页。先用 browser_open 或 browser_search 打开一个。";
    }

    public static String noPageShort() {
        return "内置浏览器还没打开过网页";
    }

    public static String readFailed() {
        return "读不到页面正文（页面可能还在加载，或内容不是文本）";
    }

    public static String readNoteLoading() {
        return "注意：这一页还在加载/跳转中，读到的可能是上一个页面。稍等一下再读一次更准。";
    }

    public static String readNoteDone() {
        return "以上是用户正在看的那个网页的可见文字。";
    }

    public static String clickTextRequired() {
        return "text 不能为空（要给页面上能看到的文字）";
    }

    public static String clickFailed() {
        return "点击没能执行（页面可能还在加载，先等它加载完或 browser_read 看一眼）";
    }

    public static String clickNote() {
        return "点完页面可能已经在跳转。要确认新页面内容用 browser_read。";
    }

    public static String noLinks() {
        return "当前页面没有列出可点的链接（可能是还没加载完，或页面本身没有链接）。";
    }

    public static String linksNote() {
        return "以上是当前页面可点的文字（「文字 -> 目标地址」）。用 browser_click 点其中一条。";
    }

    public static String textRequired() {
        return "text 不能为空";
    }

    public static String typeFailed() {
        return "输入没能执行（页面可能还在加载）";
    }

    public static String backDone() {
        return "已返回上一页。要看内容用 browser_read。";
    }

    public static String firstPage() {
        return "已经是第一页了，没有更早的历史可退（浏览器面板没关，内容还在）。";
    }

    public static String closed() {
        return "已关闭内置浏览器";
    }
}