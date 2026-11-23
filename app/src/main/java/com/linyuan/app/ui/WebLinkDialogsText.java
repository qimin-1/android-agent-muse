package com.linyuan.app.ui;

/**
 * 「网页」编辑/删除弹窗的文案（r594 收口）：改名、删除确认与回执、编辑标题、
 * 名称/网址占位、网址必填提示与保存回执。
 */
public final class WebLinkDialogsText {

    private WebLinkDialogsText() {
    }

    public static String renameButton() {
        return "改名";
    }

    public static String deleteTitle() {
        return "删除这个网页？";
    }

    public static String deleteBody(String title, String url) {
        return title + "\n" + url + "\n\n删掉后「＋」里就没有它了。";
    }

    public static String deleted(String title) {
        return "已删除：" + title;
    }

    public static String editTitle() {
        return "✏️ 编辑网页";
    }

    public static String nameHint() {
        return "名称（比如：我的记账页）";
    }

    public static String urlHint() {
        return "网址";
    }

    public static String urlRequired() {
        return "网址不能为空";
    }

    public static String saved() {
        return "已保存";
    }
}