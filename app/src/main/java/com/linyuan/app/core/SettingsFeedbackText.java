package com.linyuan.app.core;

/** 设置保存、搜索服务自检与记忆修复的用户提示。 */
public final class SettingsFeedbackText {

    private SettingsFeedbackText() { }

    public static String saved() {
        return "设置已保存";
    }

    public static String needSearchKey() {
        return "请先填写搜索服务密钥";
    }

    public static String testingSearch() {
        return "正在测试搜索服务…";
    }

    public static String searchOk(int count) {
        return "✅ 搜索服务可用（返回 " + count + " 条结果）";
    }

    public static String searchFailed(String message) {
        return "❌ 搜索服务不可用：" + message;
    }

    public static String promptUpdated() {
        return "已更新系统提示词，点「保存设置」生效";
    }

    public static String memoryRepaired(int count) {
        return "已恢复 " + count + " 条被误归档的记忆";
    }

    public static String searchProbeKeyword() {
        return "测试";
    }

    public static String searchPoolActive(int keys, int cooldownSec) {
        return "池子状态：已启用 " + keys + " 个密钥（轮询 + 冷却 "
                + Math.max(0, cooldownSec) + " 秒）";
    }

    public static String searchPoolInactive() {
        return "池子状态：未启用（用上面的单密钥）";
    }
}
