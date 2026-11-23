package com.linyuan.app.groupchat;

/**
 * 角色请求失败后的重试提示（r574 收口）：限流/普通失败 × 还能重试/已用尽四种组合，
 * 以及成员名为空时的「该角色」兜底。
 *
 * <p>冷却时长由调用方先格式化好传进来（0秒/45秒/2分…），本类只管拼整句。
 */
public final class GmRetryPolicyText {

    private GmRetryPolicyText() {
    }

    public static String actor(String memberName) {
        return memberName == null || memberName.isEmpty() ? "该角色" : memberName;
    }

    public static String rateLimitedRetrying(String wait, int attempt, int max) {
        return "上游限流：约 " + wait + " 后可再请求，"
                + "会自动重试（第 " + attempt + "/" + max + " 次）。"
                + "想更快可先换服务商（「👥 成员」或批量面板「🔁 统一设置模型」）。";
    }

    public static String rateLimitedExhausted(String wait) {
        return "上游限流：约 " + wait + " 后可再请求，自动重试已用完。"
                + "已交给管理员判断下一步（他会给你发消息）。";
    }

    public static String plainRetrying(String wait, int attempt, int max, String who) {
        return "请求没成功（非限流）。约 " + wait
                + "后自动重试（第 " + attempt + "/" + max + " 次）。"
                + "若一直失败，可到「👥 成员」给 " + who + " 换模型/服务商。";
    }

    public static String plainExhausted(int max, String who) {
        return "已自动重试 " + max + " 次仍未成功，已交给管理员判断下一步"
                + "（他会给你发消息）。也可到「👥 成员」给 " + who + " 换模型/服务商。";
    }
}