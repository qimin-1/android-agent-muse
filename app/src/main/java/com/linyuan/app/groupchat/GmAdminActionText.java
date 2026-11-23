package com.linyuan.app.groupchat;

import java.util.List;

/**
 * JSON responses and proposal text for the group admin's write tools (r526).
 *
 * <p>Covers propose_* (remove / order / member_config / add), retry_failed_role and
 * request_reenroll. The JSON wrappers live here too so the handler keeps only the
 * decisions and the database writes.
 */
public final class GmAdminActionText {

    private GmAdminActionText() { }

    public static String unknownTool(String name) {
        return "{\"success\":false,\"error\":\"未知工具 " + name + "\"}";
    }

    public static String webToolMissing() {
        return "{\"success\":false,\"error\":\"联网工具未配置\"}";
    }

    public static String namesRequired() {
        return "{\"success\":false,\"error\":\"names 不能为空（要移除的角色名，"
                + "用 list_experts 的准确名字）\"}";
    }

    public static String removeError(List<String> rejected, List<String> missing) {
        StringBuilder err = new StringBuilder("{\"success\":false,\"error\":\"没有可移除的角色");
        if (!rejected.isEmpty()) {
            err.append("；").append(GmText.joinNames(rejected, 20))
                    .append(" 是内置角色，不能删除（角色库是固定的）");
        }
        if (!missing.isEmpty()) {
            err.append("；").append(GmText.joinNames(missing, 20)).append(" 不在本群里");
        }
        err.append("。\"}");
        return err.toString();
    }

    public static String joinDun(List<String> names) {
        return String.join("、", names);
    }

    public static String removeSummary(String names) {
        return "移除角色：" + names;
    }

    public static String removeOk(int count, String names) {
        return "已提交提案（等用户点「✔ 允许」后生效）：移除 " + count + " 位角色 —— " + names
                + "。历史发言会保留，角色库不受影响。";
    }

    public static String removeBuiltinTail(String names) {
        return " 注意：" + names + " 是内置角色，不能删除。";
    }

    public static String removeMissingTail(String names) {
        return " 另有 " + names + " 不在本群里。";
    }

    public static String orderRequired() {
        return "{\"success\":false,\"error\":\"order 不能为空\"}";
    }

    public static String orderNoMatch(String given) {
        return "{\"success\":false,\"error\":\"名字一个都没匹配上，"
                + "请用 list_experts 返回的准确名字。你给的：" + given + "\"}";
    }

    public static String orderSummary(int count) {
        return "调整 " + count + " 位专家的发言顺序";
    }

    public static String orderOk(int count, String names) {
        return "已提交提案（等你确认）：把 " + count + " 位专家改为这个顺序：" + names;
    }

    public static String orderIgnored(String names) {
        return "\n⚠️ 这些名字没匹配上、已忽略：" + names;
    }

    public static String allowHint() {
        return "\n请在上面点「✔ 允许」后生效。";
    }

    public static String configNoApply(String bad) {
        return "{\"success\":false,\"error\":\"没有一条能应用，"
                + "请检查格式（专家名|字段|新值）。问题行：" + bad + "\"}";
    }

    public static String configSummary(int count) {
        return "调整 " + count + " 项专家配置";
    }

    public static String configOk(String human) {
        return "已提交提案（等你确认）：" + human;
    }

    public static String configSkipped(String bad) {
        return "\n⚠️ 这些没处理：" + bad;
    }

    public static String fieldProvider() {
        return "服务商";
    }

    public static String fieldModel() {
        return "模型";
    }

    public static String fieldThink() {
        return "思考档位";
    }

    public static String fieldActive() {
        return "参与讨论";
    }

    public static String activeValue(String value) {
        return ("1".equals(value) || fieldActive().equals(value)) ? "1" : "0";
    }

    public static String unknownField(String line) {
        return line + "（字段不认识）";
    }

    public static String changeSummary(String name, String label, String value) {
        return name + "的" + label + "→" + value;
    }

    public static String providerMissing(String name) {
        return name + "（服务商不存在）";
    }

    public static String addNone() {
        return "{\"success\":false,\"error\":\"没有可添加的角色。"
                + "用 name（单人）或 members（多人数组，每项 {name}）参数。\"}";
    }

    public static String addOk(int count, String names) {
        return "已提交提案（等用户点「✔ 允许」后一次性生效）：添加 "
                + count + " 位角色 —— " + names + "。";
    }

    public static String addMulti() {
        return "无需逐个确认，用户点一次即可全部加入。";
    }

    public static String addSingle() {
        return "请用户在上方点「✔ 允许」后生效。";
    }

    public static String celebrityNote(int count) {
        return "（其中 " + count + " 位是名人思维，进群后默认待命，"
                + "需要用户在成员页打开才参与讨论。）";
    }

    public static String adminRole() {
        return "管理员";
    }

    public static String noFailure() {
        return "{\"success\":false,\"error\":\"当前没有待处置的失败——讨论要么在正常跑，"
                + "要么已经跑完了。不需要重试。（如果你看到的是历史记录里的旧失败，忽略即可。）\"}";
    }

    public static String retryLog(String failed, boolean running) {
        return "管理员触发重试：角色=" + failed + " 线程活着=" + running;
    }

    public static String retryAnomaly(String failed, boolean running) {
        return "管理员判断可以再试，已触发重试「" + failed + "」（线程活着=" + running + "）";
    }

    public static String retryOk(String failed) {
        return "{\"success\":true,\"result\":\"已触发重试：接下来会从「" + failed
                + "」接着跑。你现在应该给用户写一条消息说明：你为什么要重试、"
                + "你判断这次失败更像是偶发问题还是配置问题。\"}";
    }

    public static String retryFailed(String message) {
        return "{\"success\":false,\"error\":\"触发重试时出错：" + message + "\"}";
    }

    public static String inactive(String name) {
        return name + "（未参与讨论）";
    }

    public static String reenrollMessage(int count, String names, String reason) {
        StringBuilder msg = new StringBuilder();
        msg.append("用户通过管理员让 ").append(count).append(" 位专家重新参与讨论：");
        msg.append(names);
        if (reason != null && !reason.isEmpty()) {
            msg.append("\n原因：").append(reason);
        }
        msg.append("\n（他们的确认状态已重置为「未确认」；请对照当前方案与用户的最新消息，"
                + "觉得需要调整就直接发言，确认没问题就再确认一次。）");
        return msg.toString();
    }

    public static String reenrollNone() {
        return "没有人的状态被改变。若这些专家本来就没确认，直接打开讨论开关让他们继续就行。";
    }

    public static String reenrollDone() {
        return "已重置为未确认。请告诉用户：打开「▶ 讨论」后他们会重新看到最新内容并自行判断。";
    }
}