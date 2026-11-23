package com.linyuan.app.groupchat;

/**
 * 「批量勾选」面板的固定文案（r511 收口）：统一设参与状态、统一换模型（可多服务商分摊）、统一设思考档位。
 *
 * <p>面板里出现两套服务商地址写法：选择卡是「N 个模型 · 地址」，下拉副标题是「地址 · N 个模型」，
 * 不要合并。改字必须同步改测试。
 */
public final class GmBatchText {

    private GmBatchText() {
    }

    public static String joinSep() {
        return "、";
    }

    // ==== 服务商选择（多选） ====

    public static String noProvidersGlobal() {
        return "还没有服务商，先到「设置 → \ud83c\udfe2 服务商（全局）」添加";
    }

    public static String pickTitle() {
        return "选择服务商（可多选）";
    }

    public static String providerName(String name) {
        return "\ud83c\udfe2 " + name;
    }

    public static String providerCardMeta(int models, String baseUrl) {
        return models + " 个模型  ·  " + baseUrl;
    }

    public static String nextButton() {
        return "下一步：选模型";
    }

    public static String pickAtLeastOne() {
        return "请至少勾选一个服务商";
    }

    public static String noCommonModel(String names) {
        return "选中的服务商（" + names + "）没有共同的模型，无法分摊。请换一组，或分批设置";
    }

    public static String providerNoModels() {
        return "该服务商还没有模型，请到「服务商（全局）」一键获取";
    }

    public static String commonModelTitle(int providers) {
        return "选一个共同模型（" + providers + " 个服务商都有）";
    }

    public static String singleModelTitle(String provider) {
        return "统一使用哪个模型？（" + provider + "）";
    }

    public static String assignedToast(int roles, String model, int providers) {
        String extra = providers > 1 ? "，将在 " + providers + " 个服务商之间分摊" : "";
        return "已为 " + roles + " 位角色选择「" + model + "」" + extra
                + "，点「\ud83d\udcbe 保存模型改动」生效";
    }

    public static String noMembers() {
        return "还没有成员";
    }

    // ==== 批量面板 ====

    public static String header() {
        return "☑ 批量参与讨论 / 选模型";
    }

    public static String selectAll() {
        return "全部";
    }

    public static String selectActive() {
        return "选已参与";
    }

    public static String selectInactive() {
        return "选未参与";
    }

    public static String memberName(String avatar, String name, boolean active) {
        return avatar + " " + name + (active ? "　✅参与讨论中" : "　⏸待命");
    }

    public static String currentModel(String model, boolean pending) {
        return "当前：" + (model != null && !model.isEmpty() ? model : "未设置")
                + (pending ? "　（已改，未保存）" : "");
    }

    public static String providerButton() {
        return "\ud83c\udfe2 服务商 ▾";
    }

    public static String modelButton() {
        return "\ud83e\udd16 模型 ▾";
    }

    public static String noProvidersLocal() {
        return "还没有服务商，先去「\ud83c\udfe2 服务商」添加";
    }

    public static String providerPickerSub(String baseUrl, int models) {
        return baseUrl + " · " + models + " 个模型";
    }

    public static String pickProviderFor(String member) {
        return "给「" + member + "」选服务商";
    }

    public static String providerChosenToast(String provider) {
        return "已选服务商「" + provider + "」，接着点「\ud83e\udd16 模型」选具体模型";
    }

    public static String pickProviderFirst() {
        return "请先选服务商";
    }

    public static String providerNoSavedModels() {
        return "该服务商没保存模型，先去服务商页添加";
    }

    public static String pickModelFor(String member, String provider) {
        return "给「" + member + "」选模型（" + provider + "）";
    }

    public static String saveModelsButton() {
        return "\ud83d\udcbe 保存模型改动";
    }

    public static String setActiveButton() {
        return "✅ 勾选的设为参与讨论";
    }

    public static String setInactiveButton() {
        return "⏸ 勾选的设为暂停讨论";
    }

    public static String batchModelButton() {
        return "\ud83d\udd01 给勾选的角色统一设置模型（可选多个服务商分摊）";
    }

    public static String batchThinkButton() {
        return "\ud83e\udde0 给勾选的角色统一设置思考档位";
    }

    public static String selectFirst() {
        return "请先勾选角色";
    }

    public static String thinkSetToast(int roles, String level) {
        return "已把 " + roles + " 位角色设为「思考：" + level + "」";
    }

    public static String activeSetToast(int roles) {
        return "已把 " + roles + " 位角色设为参与讨论";
    }

    public static String inactiveSetToast(int roles) {
        return "已把 " + roles + " 位角色设为暂停讨论";
    }

    public static String nothingChanged() {
        return "还没有改过任何模型";
    }

    public static String modelsSavedToast(int roles) {
        return "已保存 " + roles + " 个角色的模型设置";
    }

    public static String hint(int checked, int changed) {
        return "已勾选 " + checked + " 位"
                + (changed > 0 ? "　·　模型改动待保存 " + changed + " 位" : "");
    }
}