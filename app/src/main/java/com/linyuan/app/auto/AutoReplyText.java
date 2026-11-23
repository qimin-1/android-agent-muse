package com.linyuan.app.auto;

/**
 * User-visible copy, notification text and protocol keys for the auto-reply service.
 *
 * <p>Kept out of {@code AutoReplyService} so the notification wording, the reply-card
 * header and the JSON keys can be asserted on the JVM (r524).
 */
public final class AutoReplyText {

    private AutoReplyText() { }

    public static String watching() {
        return "正在看微信消息…";
    }

    public static String unfinished() {
        return "未完成";
    }

    public static String errorOutcome(String message) {
        return "出错：" + message;
    }

    public static String completedPrefix(String outcome) {
        return "已完成：" + outcome;
    }

    public static String blockedReason() {
        return "无障碍服务被系统撤销了";
    }

    public static String blockedOutcome() {
        return "被拦：无障碍没开";
    }

    public static String replyCardHeader() {
        return "📱 【微信自动回复】\n";
    }

    public static String noContent() {
        return "（无内容）";
    }

    public static String doneNoContent() {
        return "完成（无内容）";
    }

    public static String done() {
        return "完成";
    }

    public static String sourceKey() {
        return "来源";
    }

    public static String contentKey() {
        return "内容";
    }

    public static String channelName() {
        return "微信自动回复";
    }

    public static String channelDescription() {
        return "自动回复运行中的临时通知，跑完自动消失";
    }

    public static String notificationTitle() {
        return "微信自动回复";
    }

    public static String wechatAlias() {
        return "微信";
    }

    public static String enterpriseAlias() {
        return "企业";
    }

    public static String blockedChannelDescription() {
        return "自动回复相关的状态提醒（例如授权被系统撤销）";
    }

    public static String blockedNotifyTitle() {
        return "⚠️ 自动回复没能生效";
    }

    public static String blockedNotifyText(String reason) {
        return "微信来消息了，但我没法动手：" + reason + "。点这里去打开。";
    }
}