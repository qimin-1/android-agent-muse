package com.linyuan.app.core;

/** 大数字的短写法（10000 → 1万），聊天和用量面板共用。 */
public final class Fmt {

    private Fmt() { }

    public static String num(int n) {
        if (n >= 10000) {
            int w = n / 10000;
            int d = (n % 10000) / 1000;
            return d == 0 ? w + "万" : w + "." + d + "万";
        }
        return String.valueOf(n);
    }
}
