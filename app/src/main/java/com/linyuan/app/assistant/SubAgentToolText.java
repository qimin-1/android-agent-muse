package com.linyuan.app.assistant;

/** manage_sub_agent 的查询、叫停、创建、修改、删除回执与错误文案（r522 收口）。 */
public final class SubAgentToolText {

    private SubAgentToolText() { }

    public static String unknownAction() {
        return "未知 action（只支持 create / update / delete）";
    }

    public static String handleError(String message) {
        return "管子智能体时出错：" + message;
    }

    public static String providerMissing(String want, String names) {
        return "助手的服务商里没有「" + want + "」。有的：" + names;
    }

    public static String providerRequiredForModel(String names) {
        return "要指定 provider 才能用子智能体服务商里的模型。可选的：" + names;
    }

    public static String modelListEmpty(String name) {
        return "「" + name + "」还没有模型列表，让用户先到「子智能体服务商」里补上，"
                + "你不能自己编一个模型名";
    }

    public static String modelListEmptyShort(String name) {
        return "「" + name + "」还没有模型列表，让用户先补上";
    }

    public static String modelMissing(String name, String model, String models) {
        return "「" + name + "」里没有模型「" + model + "」。它有：" + models;
    }

    public static String noMatchedJobToStop() {
        return "没有匹配的活儿可以叫停";
    }

    public static String stopIssued(int count) {
        return "已发出叫停（" + count + " 个）";
    }

    public static String filterNote(String who) {
        return "，筛选：" + who;
    }

    public static String actualStateHeader() {
        return "。实际状态：\n";
    }

    public static String jobLine(String name, String id, String state) {
        return "· " + name + " job " + id + " → " + state + "\n";
    }

    public static String noMatchedJob() {
        return "（没有匹配的活儿）\n";
    }

    public static String currentJobsHeader() {
        return "现在系统里的活儿：\n";
    }

    public static String nameRequired() {
        return "name 不能为空（要给它起个名字）";
    }

    public static String nameTaken(String name) {
        return "已经有一个叫「" + name + "」的子智能体了，换个名字，"
                + "或者用 action=update 改它";
    }

    public static String panelModelMissing() {
        return "现在这个助手还没选服务商和模型，先让用户去「设置」里选一个，"
                + "子智能体跟它用同一个服务商";
    }

    public static String noPurpose() {
        return "（没写）";
    }

    public static String screenBusyCreate(String busy) {
        return "不能再建带屏幕操作工具的子智能体：「" + busy
                + "」已经在管这块屏幕了。一台手机同一时刻只能有一个无障碍操作者，"
                + "两个会互相抢焦点和输入框，谁都干不成。"
                + "要加要求就用它的「追加要求」，要换人就先删掉它或改它的工具。";
    }

    public static String created(String name, String purpose, String tools, int ctxTokens) {
        return "已创建子智能体「" + name + "」。职责："
                + (purpose.isEmpty() ? noPurpose() : purpose)
                + "；工具：" + tools
                + "；上下文：" + ctxTokens + " token。"
                + "现在可以用 call_subagent 派活给它。";
    }

    public static String agentRequired() {
        return "要指定 agent（改/删哪个子智能体）";
    }

    public static String agentNotFound(String who, String list) {
        return "没有叫「" + who + "」的子智能体。可用的有：\n" + list;
    }

    public static String fixedCannotEdit(String name) {
        return "「" + name + "」是用户固定下来的，你改不了 —— "
                + "它的职责、提示词、工具都由用户自己管。要调整，请让用户到「子智能体」里改。";
    }

    public static String fixedCannotDelete(String name) {
        return "「" + name + "」是用户固定下来的子智能体，不能删。";
    }

    public static String deleted(String name) {
        return "已删除子智能体「" + name + "」";
    }

    public static String updated(String name, String changed) {
        return "已更新子智能体「" + name + "」（"
                + (changed == null || changed.isEmpty() ? noFieldsChanged() : changed) + "）";
    }

    public static String noFieldsChanged() {
        return "没有要改的字段";
    }

    public static String nameCannotBeEmpty() {
        return "name 不能改成空";
    }

    public static String nameTakenShort(String name) {
        return "已经有一个叫「" + name + "」的了，换个名字";
    }

    public static String changedName(String name) {
        return "名字=" + name + " ";
    }

    public static String fieldPurpose() {
        return "职责 ";
    }

    public static String fieldPrompt() {
        return "提示词 ";
    }

    public static String changedThink(int level) {
        return "思考档=" + level + " ";
    }

    public static String changedCtx(int tokens) {
        return "上下文=" + tokens + " ";
    }

    public static String screenBusyUpdate(String name, String busy) {
        return "「" + name + "」不能拿屏幕操作工具：「" + busy
                + "」已经在管这块屏幕了。一台手机同一时刻只能有一个无障碍操作者。";
    }

    public static String changedTools(String tools) {
        return "工具=" + tools + " ";
    }

    public static String changedProvider(String name) {
        return "服务商=" + name + " ";
    }

    public static String changedModel(String model) {
        return "模型=" + model + " ";
    }
}