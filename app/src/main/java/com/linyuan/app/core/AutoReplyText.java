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

    public static String cannotEnableTitle() {
        return "还不能开启自动回复";
    }

    public static String accessibilityListHint() {
        return "请在列表里找到「lin渊无障碍控制」并打开";
    }

    public static String accessibilitySettingsHint() {
        return "请手动到 设置→无障碍 里打开「lin渊无障碍控制」";
    }
}