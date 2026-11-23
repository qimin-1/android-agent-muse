package com.linyuan.app.core;

/** 微信自动回复的开关状态、触发记录与权限提示文案。 */
public final class AutoReplyText {

    private AutoReplyText() { }

    public static String enabledToast() {
        return "已开启：在时段内收到微信消息会自动回复";
    }

    public static String disabledToast() {
        return "已关闭自动回复";
    }

    public static String neverTriggered() {
        return "还没有触发过。";
    }

    public static String lastTriggered(String event) {
        return "最近一次：" + event;
    }

    public static String permissionsReady() {
        return "✔ 通知使用权、无障碍服务都已开启，可以正常工作。";
    }

    /** 按缺失项拼提示；两项都缺用「、」连接，调用方只在未全齐时使用。 */
    public static String missingPermissions(boolean notification, boolean accessibility) {
        StringBuilder sb = new StringBuilder("⚠️ 还缺：");
        if (!notification) {
            sb.append("通知使用权（门铃）");
        }
        if (!notification && !accessibility) {
            sb.append("、");
        }
        if (!accessibility) {
            sb.append("无障碍服务（我的手和眼睛）");
        }
        sb.append("\n缺一个都不会生效。点这里去打开。");
        return sb.toString();
    }

    public static String permissionsAllGood() {
        return "权限都齐了";
    }

    public static String newManageLabel() {
        return "新建 / 管理";
    }

    public static String newRuleButton() {
        return "＋ 新建时段";
    }

    public static String cardTitle(String name, boolean enabled, boolean masterOff) {
        return "📱 " + name + (enabled ? "" : pausedSuffix())
                + (masterOff ? "（总开关关着）" : "");
    }

    public static String pausedSuffix() {
        return "（已暂停）";
    }

    public static String whenLine(String desc, boolean inWindow, boolean enabled) {
        return "时段：" + desc + (inWindow && enabled ? "　·　✔ 当前在时段内" : "");
    }

    public static String deleteTitle() {
        return "删除这个回复时段？";
    }

    public static String deleteBody(String name, String desc) {
        return name + "\n" + desc + "\n\n删除后这个时段不再触发自动回复，无法恢复。";
    }

    public static String toggleLabel(boolean enabled) {
        return enabled ? "暂停" : "启用";
    }

    public static String toggleToast(boolean enabled) {
        return enabled ? "该时段已启用" : "该时段已暂停";
    }

    public static String taskToggleToast(boolean nowEnabled) {
        return nowEnabled ? "已启用" : "已暂停";
    }

    public static String weekdayButton(String dayName) {
        return "周" + dayName;
    }

    public static String weekdayPickerTitle() {
        return "星期几";
    }

    public static String thinkPickerTitle() {
        return "思考深度";
    }

    public static String quickClear() {
        return "清空";
    }

    public static String quickEveryDay() {
        return "每天";
    }

    public static String quickWorkday() {
        return "工作日";
    }

    public static String startDisplay(String hourMinute) {
        return "从　" + hourMinute + "　▾";
    }

    public static String endDisplay(String hourMinute) {
        return "到　" + hourMinute + "　▾";
    }

    public static String previewLine(String describe) {
        return "这段期间收到微信消息会自动回复：\n" + describe;
    }

    public static String blockedTitle() {
        return "自动回复没能生效";
    }

    public static String blockedBody(String reason, String missingHint) {
        return "期间收到了微信消息，但因为「" + reason + "」，我没有动手。\n\n"
                + (missingHint == null ? "" : missingHint);
    }

    public static String cannotEnableTitle() {
        return "还不能开启自动回复";
    }

    public static String accessibilityListHint() {
        return "请在列表里找到「lin渊无障碍控制」并打开";
    }

    public static String accessibilitySettingsHint() {
        return "请手动到 设置→无障碍 里打开「lin渊无障碍控制」";
    }

    public static String openSettings() {
        return "去打开";
    }

    public static String reminderFailed() {
        return "提醒失败: ";
    }
}