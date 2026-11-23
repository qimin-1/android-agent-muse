package com.linyuan.app.groupchat;

/**
 * 自动回复入口的固定文案（r535 收口）：授权引导、拦截事件、提示与日志。
 *
 * <p>这些字符串会出现在系统权限弹窗、桌面 Toast、自动回复状态行与 Logcat 里；
 * 「没动：」前缀是状态行的既有约定，改字必须同步改测试。
 */
final class AutoReplyFlowText {

    private AutoReplyFlowText() {
    }

    // ==== 授权引导 ====

    static String missingBothPermissions() {
        return "还缺两个授权，缺一个都不行：\n\n"
                + "① 通知使用权 —— 这是「门铃」，没有它我收不到微信来消息的信号。\n"
                + "② 无障碍服务 —— 这是「我的手和眼睛」，没有它我进不去微信、点不了、打不了字。\n\n"
                + "点确定后我会依次带你过去打开。";
    }

    static String missingNotifPermission() {
        return "还缺「通知使用权」。\n\n"
                + "它是这个功能的**门铃**：没有它，微信来消息时我根本收不到信号，"
                + "也就无从谈起自动回复。\n\n"
                + "点确定后我带你过去打开。";
    }

    static String missingAccessibilityPermission() {
        return "还缺「无障碍服务」。\n\n"
                + "它是我的**手和眼睛**：没有它，我进不去微信、读不了消息、也打不了字。\n\n"
                + "点确定后我带你过去打开。";
    }

    // ==== 占用位日志 ====

    static String acquiredLog(String trigger) {
        return "激活 AI（触发源：" + trigger + "）";
    }

    static String releasedLog(String reason, String trigger) {
        return "AI 收工，重新允许激活（" + reason
                + "，本轮触发源：" + trigger + "）";
    }

    // ==== 时段 / 忙 ====

    static String outOfWindowLog() {
        return "不在允许回复的时段内，忽略";
    }

    static String outOfWindowEvent() {
        return "没动：不在你设定的时段内";
    }

    static String busyLog() {
        return "AI 正在干活，本次通知忽略（不排队）";
    }

    static String notificationError(Throwable t) {
        return "通知入口异常: " + t;
    }

    // ==== 让路：主对话 / 通话 ====

    static String inMainChatLog() {
        return "用户正在主对话，本次不抢手机";
    }

    static String inMainChatEvent() {
        return "没动：你正在用主对话（这是你要求的保护，退到桌面就会自动回复）";
    }

    static String inMainChatToast() {
        return "微信来了消息，但你正在用主对话 —— 按你的设置没有抢手机。\n"
                + "（退到桌面后，新消息才会自动回复）";
    }

    static String inCallLog() {
        return "用户正在通话中，本次不抢手机";
    }

    static String inCallEvent() {
        return "没动：你正在通话";
    }

    static String inCallToast() {
        return "微信来了消息，但你正在通话中 —— 没有抢手机。";
    }

    // ==== 权限被系统收回 ====

    static String blockedNoAccessibility() {
        return "无障碍服务没开";
    }

    static String accessibilityRevokedEvent() {
        return "没动：无障碍服务被系统撤销了（重装 App 会这样）";
    }

    static String accessibilityRevokedToast() {
        return "微信来了消息，但「无障碍服务」被系统关掉了，我进不去微信。\n"
                + "重装 App 后 ColorOS 会静默撤销它 —— 去把它重新打开。";
    }

    static String blockedNoNotif() {
        return "通知使用权没了";
    }

    static String noNotifEvent() {
        return "没动：通知使用权没了";
    }

    // ==== 起服务 ====

    static String triggerWeChat() {
        return "微信消息";
    }

    static String triggeredEvent() {
        return "已触发：正在进微信帮你看消息…";
    }

    static String serviceFailRelease(String reason) {
        return "服务启动失败：" + reason;
    }

    static String serviceFailLog(Throwable t) {
        return "起服务失败: " + t;
    }

    static String serviceFailEvent(String reason) {
        return "没动：服务起不来（" + reason + "）";
    }
}