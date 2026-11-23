package com.linyuan.app.ui;

/** 「子智能体服务商」面板的固定文案：卡片、编辑器、模型池工具行与全部提示。 */
public final class AsstProviderText {

    private AsstProviderText() { }

    public static String title() {
        return "🏢 子智能体服务商";
    }

    public static String add() {
        return "＋ 新建";
    }

    public static String empty() {
        return "还没有。这里加的服务商只给子智能体用 —— 主助手自己用设置页的全局服务商，它建子智能体时从这里挑。";
    }

    public static String meta(String url, int models) {
        return url + "　·　" + models + " 个模型";
    }

    public static String deleteTitle() {
        return "删除服务商";
    }

    public static String deleteMessage(String name) {
        return "「" + name + "」会从助手这里移除，不可恢复。";
    }

    public static String deleted() {
        return "已删除";
    }

    public static String modelLabel() {
        return "模型";
    }

    public static String newTitle() {
        return "新建子智能体服务商";
    }

    public static String editTitle(String name) {
        return "编辑：" + name;
    }

    public static String nameLabel() {
        return "名字";
    }

    public static String nameHint() {
        return "比如：本地中转";
    }

    public static String urlLabel() {
        return "接口地址";
    }

    public static String keyLabel() {
        return "密钥";
    }

    public static String searchHint() {
        return "🔍 搜索模型名";
    }

    public static String clear() {
        return "清空";
    }

    public static String selectAll() {
        return "全选";
    }

    public static String selected(int selected, int total) {
        return "已选 " + selected + " / 共 " + total + " 个";
    }

    public static String noModels() {
        return "还没有模型 —— 点下面「⬇ 一键获取模型」，或在下面手动加一个";
    }

    public static String noMatch() {
        return "没有匹配的模型";
    }

    public static String manualHint() {
        return "手动加一个模型名";
    }

    public static String addModel() {
        return "＋ 添加";
    }

    public static String modelNameFirst() {
        return "先填模型名";
    }

    public static String modelListed() {
        return "列表里已经有了";
    }

    public static String fetchModels() {
        return "⬇ 一键获取模型";
    }

    public static String urlFirst() {
        return "请先填接口地址";
    }

    public static String fetching() {
        return "正在获取模型列表…";
    }

    public static String fetched(int count, int added) {
        return "拿到 " + count + " 个模型" + (added > 0 ? "，新来 " + added + " 个，勾上要用的" : "");
    }

    public static String fetchFailed(String message) {
        return "获取失败：" + message;
    }

    public static String testAll() {
        return "🧪 测试全部模型";
    }

    public static String nothingToTest() {
        return "还没有模型可测";
    }

    public static String testing(int count) {
        return "开始测试 " + count + " 个模型…";
    }

    public static String testResultLabel(int ok, int fail) {
        return "🧪 " + ok + " 通 / " + fail + " 不通";
    }

    public static String testFinished(int ok, int fail) {
        return "测试完成：" + ok + " 个可用，" + fail + " 个不可用";
    }

    public static String nameFirst() {
        return "先给它起个名字";
    }

    public static String urlRequired() {
        return "接口地址不能空";
    }

    public static String duplicateName(String name) {
        return "已经有一个叫「" + name + "」的了";
    }

    public static String saved(String name) {
        return "已保存：" + name;
    }
}