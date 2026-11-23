package com.linyuan.app.dsh;

/**
 * 电脑端（dsh）工具结果的固定文案（r529 收口）。
 *
 * <p>这些字符串是工具返回给模型的文本：任务查询、取消、电脑端模型/专家角色/插件/设置清单。
 * 与 {@link DshControlText}（界面上的按钮与弹窗）分开，改字必须同步改测试。
 */
public final class DshToolText {

    private DshToolText() {
    }

    public static String unknownAction(String action) {
        return "未知 action：" + action;
    }

    // ==== task_status ====

    public static String noTask() {
        return "当前对话还没有电脑任务。";
    }

    public static String stillRunning() {
        return "\n（电脑还在执行，稍后再查）";
    }

    // ==== cancel_task ====

    public static String cancelNotFound() {
        return "没有找到要取消的任务。";
    }

    public static String cancelEnded(String status) {
        return "任务已经结束了（" + status + "），不需要取消。";
    }

    public static String cancelFailed() {
        return "取消失败：任务还没被电脑端接收，或连接已断开。";
    }

    public static String cancelSent() {
        return "已向电脑发送取消请求。";
    }

    // ==== laptop_status ====

    public static String laptopHeader() {
        return "电脑：";
    }

    public static String modelHeader() {
        return "\n模型：";
    }

    public static String thinkSuffix(String effort) {
        return "（思考 " + effort + "）";
    }

    public static String bindingHeader() {
        return "\n本对话电脑会话：";
    }

    public static String presetSuffix(String preset) {
        return "（角色 " + preset + "）";
    }

    public static String noBinding() {
        return "\n本对话还没绑定电脑会话（先发一个任务）";
    }

    public static String presetsHeader() {
        return "\n专家角色：";
    }

    public static String followDefault() {
        return "跟随默认";
    }

    public static String presetsTail(String def, int count) {
        return "（默认 " + def + "，共 " + count + " 个；对新会话生效）";
    }

    public static String pluginsCount(int count) {
        return "\n插件：" + count + " 个";
    }

    // ==== laptop_models ====

    public static String defaultHeader() {
        return "默认：";
    }

    public static String thinkLabel() {
        return " 思考: ";
    }

    public static String failuresHeader() {
        return "\n\n不可用：";
    }

    public static String failureSeparator() {
        return "；";
    }

    // ==== laptop_set_model ====

    public static String needProviderModel() {
        return "需要 provider 和 model（先用 laptop_models 查）。";
    }

    public static String switchedTo(String label, String effort) {
        return "已把本对话绑定的电脑会话切到：" + label
                + (effort.isEmpty() ? "" : "（思考 " + effort + "）");
    }

    // ==== laptop_presets ====

    public static String presetsTitle() {
        return "电脑端专家角色：";
    }

    public static String none() {
        return "（无）";
    }

    public static String nameSuffix(String name) {
        return "（" + name + "）";
    }

    public static String defaultTag() {
        return " [默认]";
    }

    public static String descPrefix() {
        return " — ";
    }

    public static String presetsFooter() {
        return "\n\n用 laptop_set_preset 选择；只对之后新建的电脑会话生效。";
    }

    // ==== laptop_set_preset ====

    public static String needPreset() {
        return "需要 preset（先用 laptop_presets 查）。";
    }

    public static String presetSet(String preset) {
        return "已把电脑端之后新建会话的专家角色设为：" + preset + "（已绑定的会话不变）。";
    }

    // ==== laptop_plugins ====

    public static String pluginsTitle(int total, int enabled) {
        return "电脑端插件 " + total + " 个（启用 " + enabled + "）：\n";
    }

    public static String pluginsTruncated() {
        return "…（其余省略；这里是只读清单）";
    }

    // ==== laptop_settings ====

    public static String settingsTitle(int count) {
        return "电脑端设置命名空间 " + count + " 组";
    }

    public static String settingsWritable() {
        return "（电脑端可写）：";
    }

    public static String settingsReadonly() {
        return "（电脑端只读）：";
    }

    public static String settingsFooter() {
        return "\n\n这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。";
    }

    // ==== truncate ====

    public static String truncatedSuffix() {
        return "\n…（已截断）";
    }
}