package com.linyuan.app.ui;

/** 灵动岛跑马灯文本的截尾与思考点（r622 从 BrowserIslandView 外提，纯函数，逐行不变）。 */
final class IslandMarqueeText {

    private IslandMarqueeText() { }

    static String dots(long now, int max) {
        int n = (int) ((now / 400) % (max + 1));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) {
            b.append("·");
        }
        return b.toString();
    }

    static String tail(String s, int max) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        s = s.replace("\n", " ").trim();
        if (s.length() <= max) {
            return s;
        }
        int start = s.length() - max;

        if (start > 0 && start < s.length()
                && Character.isLowSurrogate(s.charAt(start))
                && Character.isHighSurrogate(s.charAt(start - 1))) {
            start--;
        }
        return "…" + s.substring(start);
    }
}