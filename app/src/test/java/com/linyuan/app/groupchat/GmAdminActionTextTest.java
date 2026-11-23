package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** 管理员写操作回执与错误 JSON 的精确值（r526 收口）。 */
public class GmAdminActionTextTest {

    @Test
    public void dispatchAndRemoveCopyIsExact() {
        assertEquals("{\"success\":false,\"error\":\"未知工具 x\"}",
                GmAdminActionText.unknownTool("x"));
        assertEquals("{\"success\":false,\"error\":\"联网工具未配置\"}",
                GmAdminActionText.webToolMissing());
        assertEquals("{\"success\":false,\"error\":\"names 不能为空（要移除的角色名，"
                        + "用 list_experts 的准确名字）\"}",
                GmAdminActionText.namesRequired());
        assertEquals("{\"success\":false,\"error\":\"没有可移除的角色；甲 是内置角色，"
                        + "不能删除（角色库是固定的）；乙 不在本群里。\"}",
                GmAdminActionText.removeError(Arrays.asList("甲"), Arrays.asList("乙")));
        assertEquals("{\"success\":false,\"error\":\"没有可移除的角色。\"}",
                GmAdminActionText.removeError(Collections.<String>emptyList(),
                        Collections.<String>emptyList()));
        assertEquals("a、b", GmAdminActionText.joinDun(Arrays.asList("a", "b")));
        assertEquals("移除角色：甲、乙", GmAdminActionText.removeSummary("甲、乙"));
        assertEquals("已提交提案（等用户点「✔ 允许」后生效）：移除 2 位角色 —— 甲、乙。"
                        + "历史发言会保留，角色库不受影响。",
                GmAdminActionText.removeOk(2, "甲、乙"));
        assertEquals(" 注意：甲 是内置角色，不能删除。",
                GmAdminActionText.removeBuiltinTail("甲"));
        assertEquals(" 另有 乙 不在本群里。", GmAdminActionText.removeMissingTail("乙"));
    }

    @Test
    public void orderCopyIsExact() {
        assertEquals("{\"success\":false,\"error\":\"order 不能为空\"}",
                GmAdminActionText.orderRequired());
        assertEquals("{\"success\":false,\"error\":\"名字一个都没匹配上，"
                        + "请用 list_experts 返回的准确名字。你给的：甲，乙\"}",
                GmAdminActionText.orderNoMatch("甲，乙"));
        assertEquals("调整 3 位专家的发言顺序", GmAdminActionText.orderSummary(3));
        assertEquals("已提交提案（等你确认）：把 3 位专家改为这个顺序：甲、乙、丙",
                GmAdminActionText.orderOk(3, "甲、乙、丙"));
        assertEquals("\n⚠️ 这些名字没匹配上、已忽略：丁",
                GmAdminActionText.orderIgnored("丁"));
        assertEquals("\n请在上面点「✔ 允许」后生效。", GmAdminActionText.allowHint());
    }

    @Test
    public void memberConfigCopyIsExact() {
        assertEquals("{\"success\":false,\"error\":\"没有一条能应用，"
                        + "请检查格式（专家名|字段|新值）。问题行：甲|x\"}",
                GmAdminActionText.configNoApply("甲|x"));
        assertEquals("调整 2 项专家配置", GmAdminActionText.configSummary(2));
        assertEquals("已提交提案（等你确认）：甲 的 模型",
                GmAdminActionText.configOk("甲 的 模型"));
        assertEquals("\n⚠️ 这些没处理：甲|x", GmAdminActionText.configSkipped("甲|x"));
        assertEquals("服务商", GmAdminActionText.fieldProvider());
        assertEquals("模型", GmAdminActionText.fieldModel());
        assertEquals("思考档位", GmAdminActionText.fieldThink());
        assertEquals("参与讨论", GmAdminActionText.fieldActive());
        assertEquals("1", GmAdminActionText.activeValue("1"));
        assertEquals("1", GmAdminActionText.activeValue("参与讨论"));
        assertEquals("0", GmAdminActionText.activeValue("0"));
        assertEquals("甲|x|y（字段不认识）", GmAdminActionText.unknownField("甲|x|y"));
        assertEquals("甲的模型→m1", GmAdminActionText.changeSummary("甲", "模型", "m1"));
        assertEquals("p（服务商不存在）", GmAdminActionText.providerMissing("p"));
    }

    @Test
    public void addMemberCopyIsExact() {
        assertEquals("{\"success\":false,\"error\":\"没有可添加的角色。"
                        + "用 name（单人）或 members（多人数组，每项 {name}）参数。\"}",
                GmAdminActionText.addNone());
        assertEquals("已提交提案（等用户点「✔ 允许」后一次性生效）：添加 2 位角色 —— 甲、乙。",
                GmAdminActionText.addOk(2, "甲、乙"));
        assertEquals("无需逐个确认，用户点一次即可全部加入。", GmAdminActionText.addMulti());
        assertEquals("请用户在上方点「✔ 允许」后生效。", GmAdminActionText.addSingle());
        assertEquals("（其中 2 位是名人思维，进群后默认待命，"
                        + "需要用户在成员页打开才参与讨论。）",
                GmAdminActionText.celebrityNote(2));
        assertEquals("管理员", GmAdminActionText.adminRole());
    }

    @Test
    public void retryCopyIsExact() {
        assertEquals("{\"success\":false,\"error\":\"当前没有待处置的失败——讨论要么在正常跑，"
                        + "要么已经跑完了。不需要重试。（如果你看到的是历史记录里的旧失败，忽略即可。）\"}",
                GmAdminActionText.noFailure());
        assertEquals("管理员触发重试：角色=甲 线程活着=true",
                GmAdminActionText.retryLog("甲", true));
        assertEquals("管理员判断可以再试，已触发重试「甲」（线程活着=false）",
                GmAdminActionText.retryAnomaly("甲", false));
        assertEquals("{\"success\":true,\"result\":\"已触发重试：接下来会从「甲」接着跑。"
                        + "你现在应该给用户写一条消息说明：你为什么要重试、"
                        + "你判断这次失败更像是偶发问题还是配置问题。\"}",
                GmAdminActionText.retryOk("甲"));
        assertEquals("{\"success\":false,\"error\":\"触发重试时出错：boom\"}",
                GmAdminActionText.retryFailed("boom"));
    }

    @Test
    public void reenrollCopyIsExact() {
        assertEquals("甲（未参与讨论）", GmAdminActionText.inactive("甲"));
        assertEquals("用户通过管理员让 2 位专家重新参与讨论：甲、乙\n"
                        + "（他们的确认状态已重置为「未确认」；请对照当前方案与用户的最新消息，"
                        + "觉得需要调整就直接发言，确认没问题就再确认一次。）",
                GmAdminActionText.reenrollMessage(2, "甲、乙", ""));
        assertEquals("用户通过管理员让 2 位专家重新参与讨论：甲、乙\n原因：改需求\n"
                        + "（他们的确认状态已重置为「未确认」；请对照当前方案与用户的最新消息，"
                        + "觉得需要调整就直接发言，确认没问题就再确认一次。）",
                GmAdminActionText.reenrollMessage(2, "甲、乙", "改需求"));
        assertEquals("没有人的状态被改变。若这些专家本来就没确认，直接打开讨论开关让他们继续就行。",
                GmAdminActionText.reenrollNone());
        assertEquals("已重置为未确认。请告诉用户：打开「▶ 讨论」后他们会重新看到最新内容并自行判断。",
                GmAdminActionText.reenrollDone());
    }
}