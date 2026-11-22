package com.linyuan.app.groupchat;

/** 管理员回合异常、生成循环核验与接管失败时的四段固定文案。 */
final class GmAdminFailureText {

    private GmAdminFailureText() { }

    static String turnFailed(String err) {
        return "❌ 出错了：" + err;
    }

    static String phantomReviewed(String who, String answer) {
        return "⚠️ 「" + who + "」生成循环，我已核验：\n\n" + answer;
    }

    static String takeoverReviewed(String who, int attempts, String answer) {
        return "⚠️ 「" + who + "」反复请求失败（已试 " + attempts + " 次），我的判断：\n\n" + answer;
    }

    static String takeoverAnalysisFailed(String err) {
        return "⚠️ 有角色反复请求失败，但我在尝试分析时也出错了："
                + (err == null ? "未知错误" : err);
    }
}