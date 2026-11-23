package com.linyuan.app.tools;

/**
 * app_control 工具的结果文案（r533 收口）。
 *
 * <p>通话/切页/新建对话/设置读写/打字通道开关的固定文本与状态 JSON 的键名都在这里；
 * 键名是模型读取的字段，不能随手改，改字必须同步改测试。
 */
public final class AppControlToolText {

    /** ime_status 返回的 JSON 键名（模型按这些键判断输入法状态）。 */
    public static final String KEY_IME_ENABLED = "打字通道已启用";
    public static final String KEY_IME_OURS = "现在是打字通道";
    public static final String KEY_IME_HELD = "保持状态（打完不切回）";
    public static final String KEY_IME_CAN_SILENT = "可自动切换（有权限）";
    public static final String KEY_IME_CURRENT = "当前输入法";
    public static final String KEY_IME_SAVED = "你原来的输入法";

    private AppControlToolText() {
    }

    // ==== 通话 / 页面 ====

    public static String callOpened() {
        return "已打开语音通话";
    }

    public static String callEnded() {
        return "已挂断电话";
    }

    public static String newChatStarted() {
        return "已新建对话";
    }

    public static String settingsOpened() {
        return "已打开设置页";
    }

    public static String chatOpened() {
        return "已回到对话页";
    }

    public static String historyOpened() {
        return "已打开历史对话列表";
    }

    // ==== 设置读写 ====

    public static String currentSettingsPrefix() {
        return "当前设置：\n";
    }

    public static String setNeedsKey() {
        return "set_setting 需要 key 参数";
    }

    public static String emptyValue() {
        return "（空）";
    }

    public static String changed(String key, String value) {
        return "已把 " + key + " 改为 " + (value.isEmpty() ? emptyValue() : value);
    }

    public static String unsupportedKey(String key) {
        return "不支持的设置项：" + key;
    }

    public static String unknownAction() {
        return "未知 app_control 操作";
    }

    // ==== 打字通道 ====

    public static String imeNotEnabled() {
        return "打字通道还没在系统里启用。请先在 设置→打字通道 里点「去开启」，"
                + "在系统输入法列表里勾选「lin渊打字通道」";
    }

    public static String imeOnDone() {
        return "已切到「lin渊打字通道」输入法，并且会一直保持（之后我打字不会再自动切回）。"
                + "你可以连续让我输入；用完了对我说「切回我的输入法」即可";
    }

    public static String imeSwitchFailed() {
        return "切换失败（没有权限或系统拒绝）";
    }

    public static String imeNoPermission() {
        return "这台机器没给「自动切换输入法」的权限（系统级，App 申请不到），"
                + "已帮你弹出输入法选择器，请点「lin渊打字通道」——"
                + "点完它就会保持住，之后我打字不会再自动切回";
    }

    public static String imeAlreadyOff(String current) {
        return "现在用的不是打字通道了（当前：" + current + "），无需切换";
    }

    public static String imeBackToUser(String saved) {
        return "已切回你的输入法" + (saved == null || saved.isEmpty() ? "" : "（" + saved + "）");
    }

    public static String imeServiceDown() {
        return "没能自动切回：打字通道服务当前不在运行。"
                + "请到系统设置→输入法 里手动切回你的输入法，或先打开一下本 App 让服务起来再试";
    }
}