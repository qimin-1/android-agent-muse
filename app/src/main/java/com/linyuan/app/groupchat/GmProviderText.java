package com.linyuan.app.groupchat;

import java.util.List;

/**
 * 服务商管理页、服务商选择弹窗与服务商编辑弹窗的固定文案（r513 收口）。
 *
 * <p>四块：管理页（添加按钮、说明、空态、服务商卡、删除确认）、全局选择弹窗（标题、添加、说明、卡片模型数、
 * 删除确认）、编辑器（标题、三个字段标签与提示、模型列表标签与空态、单个测试与批量勾选/删除、添加一行、
 * 一键获取与一键测试）、保存校验。
 *
 * <p>两个删除确认的正文不同：管理页会提醒「角色会失去可选的模型来源」，弹窗里只写「删除后需重新添加」，
 * 别为了省一个布尔把两句合成一句。
 */
public final class GmProviderText {

    private GmProviderText() {
    }

    // ==== 管理页 ====

    public static String addProvider() {
        return "＋ 添加服务商";
    }

    public static String managerHint() {
        return "服务商 = 一个请求地址 + 一组模型名。保存后，创建/编辑角色时可直接「选服务商 → 选模型」，"
                + "不用手填地址和密钥。模型支持一键获取或单个添加。";
    }

    public static String emptyList() {
        return "还没有服务商。";
    }

    public static String providerName(String name) {
        return "\ud83c\udfe2 " + name;
    }

    public static String providerModels(String baseUrl, List<String> models) {
        return baseUrl + "\n模型：" + String.join("、", models);
    }

    public static String deleteTitle() {
        return "删除服务商？";
    }

    /** 管理页要提醒角色失去模型来源；弹窗里只提醒需要重新添加。 */
    public static String deleteMessage(String name, String baseUrl, boolean fromManager) {
        return providerName(name) + "\n" + baseUrl + "\n\n"
                + (fromManager
                ? "用该服务商的角色会失去可选的模型来源，删除后需重新添加。"
                : "删除后需重新添加。");
    }

    // ==== 全局选择弹窗 ====

    public static String dialogTitle() {
        return "\ud83c\udfe2 服务商（全局）";
    }

    public static String addShort() {
        return "＋ 添加";
    }

    public static String dialogHint() {
        return "服务商 = 一个请求地址 + 一组模型。在这里添加好之后，角色、群聊、方案提炼等所有地方都能直接"
                + "「选服务商 → 选模型」。";
    }

    /** 弹窗卡片只列前 6 个模型，多出来的用省略号收尾。 */
    public static String dialogModels(String baseUrl, List<String> models) {
        return baseUrl + "\n模型（" + models.size() + "）："
                + (models.isEmpty()
                ? "（暂无，点编辑一键获取）"
                : String.join("、", models.subList(0, Math.min(6, models.size())))
                        + (models.size() > 6 ? "…" : ""));
    }

    // ==== 编辑器 ====

    public static String editorTitle(boolean isNew) {
        return isNew ? "添加服务商" : "编辑服务商";
    }

    public static String nameLabel() {
        return "服务商名称";
    }

    public static String nameHint() {
        return "如：websearch 中转 / 阿里百炼";
    }

    public static String baseLabel() {
        return "请求地址";
    }

    public static String baseHint() {
        return "OpenAI 兼容地址，如 https://xxx/v1";
    }

    public static String keyLabel() {
        return "API Key";
    }

    public static String keyHint() {
        return "该服务商的密钥";
    }

    public static String modelListLabel() {
        return "模型列表（可单个测试 / 一键测试全部）";
    }

    public static String emptyModels() {
        return "（还没有模型）";
    }

    public static String modelName(String name) {
        return "• " + name;
    }

    // ==== 单个模型行 ====

    public static String testButton() {
        return "测试";
    }

    public static String testingPlaceholder() {
        return "…";
    }

    public static String deleteModelIcon() {
        return "\u2715";
    }

    public static String deleteModelTitle() {
        return "删除模型？";
    }

    public static String deleteModelMessage(String name) {
        return "• " + name + "\n\n" + editOnlyNote();
    }

    // ==== 批量勾选 ====

    public static String selectAll() {
        return "全选";
    }

    public static String selectNone() {
        return "取消全选";
    }

    public static String deleteChecked() {
        return "删除勾选";
    }

    public static String needChecked() {
        return "先勾选要删除的模型";
    }

    public static String deleteCheckedTitle(int count) {
        return "删除勾选的 " + count + " 个模型？";
    }

    public static String deleteCheckedMessage(int count, List<String> names) {
        return "共 " + count + " 个：" + String.join("、", names) + "\n\n" + editOnlyNote();
    }

    private static String editOnlyNote() {
        return "只是从编辑列表里移除；点「保存」后才真正生效，点「取消」不影响原数据。";
    }

    // ==== 添加一行 ====

    public static String modelInputHint() {
        return "输入模型名，如 deepseek-v4-flash-0731";
    }

    public static String needModelName() {
        return "请输入模型名";
    }

    public static String modelExists() {
        return "已存在该模型";
    }

    // ==== 一键获取 / 一键测试 ====

    public static String fetchModels() {
        return "⬇ 一键获取模型（可勾选保存）";
    }

    public static String needBaseUrl() {
        return "请先填请求地址";
    }

    public static String fetchingModels() {
        return "正在获取模型列表…";
    }

    public static String fetchFailedTitle() {
        return "获取模型列表失败";
    }

    public static String gotIt() {
        return "知道了";
    }

    public static String fetchFailedToast(String message) {
        return "获取失败：" + message;
    }

    public static String testAll() {
        return "\ud83e\uddea 一键测试全部模型";
    }

    public static String noModels() {
        return "还没有模型";
    }

    public static String testingCount(int count) {
        return "开始测试 " + count + " 个模型…";
    }

    public static String testDone() {
        return "测试完成";
    }

    // ==== 保存 ====

    public static String savedSynced(int touched) {
        return "服务商已保存，" + touched + " 位角色的地址/密钥已同步更新";
    }

    public static String needNameAndBase() {
        return "名称和请求地址必填";
    }
}