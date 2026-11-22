package com.linyuan.app.ai;

/** 群聊成员工具（拉人 / 提问 / 收敛 / 沉默 / 反馈 / 联网）的返回文案。 */
public final class GmToolReplies {

    private GmToolReplies() { }

    public static String pullEmptyName() {
        return "{\"success\":false,\"error\":\"name 参数不能为空，请填要拉回的专家名字\"}";
    }

    public static String pullNotInList(String name) {
        return "{\"success\":false,\"error\":\"名单里没有叫「" + name
                + "」的专家。只能用工具描述里列出的名字（他可能已经回来了，或本来就在讨论）\"}";
    }

    public static String pullLimit() {
        return "{\"success\":false,\"error\":\"本次发言拉人过多（上限 5 位），只拉真正需要的\"}";
    }

    public static String pullAlready(String name) {
        return "{\"success\":true,\"message\":\"" + name + " 已经在你要拉的名单里了\"}";
    }

    public static String pullScheduled(String name) {
        return "{\"success\":true,\"message\":\"已安排把 " + name
                + " 拉回讨论（从下一轮开始他会重新参与）。请继续按格式输出你的正式发言。\"}";
    }

    public static String askEmpty() {
        return "{\"success\":false,\"error\":\"question 参数不能为空，请填写要问用户的完整问题文字\"}";
    }

    public static String askLimit() {
        return "{\"success\":false,\"error\":\"本轮提问过多（上限 8 条），只保留真正需要用户拍板的问题\"}";
    }

    public static String askRecorded() {
        return "{\"success\":true,\"message\":\"问题已记录，将汇总进询问稿统一问用户。"
                + "发言里不用再写「【提问】」字样，请继续按格式输出正式发言。\"}";
    }

    public static String confirmUnsupported() {
        return "当前环境不支持收敛确认（没有可用的群工具通道）";
    }

    public static String confirmNoResult() {
        return "收敛确认未返回结果";
    }

    public static String passRecorded() {
        return "{\"success\":true,\"message\":\"已记为沉默轮次（其他角色看不到这条）。"
                + "如果你其实有实质内容要补充，现在就在发言里写出来并不要调用本工具。\"}";
    }

    public static String reportEmpty() {
        return "{\"success\":false,\"error\":\"title 与 detail 不能同时为空，请说清你要反馈什么\"}";
    }

    public static String reportLimit() {
        return "{\"success\":false,\"error\":\"本轮反馈过多（上限 5 条），请只报最重要的\"}";
    }

    public static String reportRecorded() {
        return "{\"success\":true,\"message\":\"已记录，用户会在「💬 反馈」里看到。"
                + "这**不会暂停讨论**，请继续按格式输出正式发言。\"}";
    }

    public static String webNotConfigured() {
        return "该角色没有配置联网工具";
    }

    public static String webCanceled() {
        return "{\"error\":\"已取消\"}";
    }
}