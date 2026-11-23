package com.linyuan.app.ui;

/**
 * 生成图片轮播的页码指示与标题（r603 收口）。
 */
public final class ImageGenSectionText {

    private ImageGenSectionText() {
    }

    public static String indicator(int index, int total) {
        return "← 第 " + index + " / " + total + " 张，左右滑动切换 →";
    }

    public static String title(int count) {
        return "🖼 图片生成（" + count + "张）";
    }
}