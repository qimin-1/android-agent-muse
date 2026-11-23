package com.linyuan.app.tools;

/**
 * 「我做的网页」工具的校验与回执（r590 收口）：保存/更新/删除/找不到四类回执，
 * 两条参数错误与未知 action。
 */
public final class WebLinkToolText {

    private WebLinkToolText() {
    }

    public static String urlRequired() {
        return "url 是空的 —— 用户给的地址要放进来";
    }

    public static String updated(String title) {
        return "这个地址之前就存过，已更新成「" + title + "」（＋ 面板 → 我做的网页 里能看到）";
    }

    public static String writeFailed() {
        return "写入失败";
    }

    public static String saved(String title) {
        return "已加好「" + title + "」（＋ 面板 → 我做的网页，点一下就能打开）";
    }

    public static String removeNeedsTitle() {
        return "remove 要带上 title（先用 list 看看有哪些）";
    }

    public static String removed(String title) {
        return "已从「我做的网页」里删掉：" + title;
    }

    public static String missing(String title) {
        return "没有名字正好叫「" + title + "」的网页；先 list 看看";
    }

    public static String actionInvalid() {
        return "action 只能是 save / list / remove";
    }
}