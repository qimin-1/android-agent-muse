package com.linyuan.app.data;

/**
 * 群成员确认轮次回写（GmMemberStore）的失败日志（r605 收口）。
 */
public final class GmMemberStoreText {

    private GmMemberStoreText() {
    }

    public static String confirmRoundFailed(String message) {
        return "setGmMemberConfirmedRound 失败: " + message;
    }
}