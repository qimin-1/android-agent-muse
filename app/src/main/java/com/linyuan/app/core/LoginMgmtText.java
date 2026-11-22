package com.linyuan.app.core;

/** ＋弹窗第三页「已记住的登录账号」行的两态文案。 */
public final class LoginMgmtText {

    private LoginMgmtText() { }

    public static String row(int savedCount) {
        if (savedCount == 0) {
            return "🔑 已记住的登录账号：还没有";
        }
        return "🔑 已记住的登录账号（" + savedCount + "）";
    }
}