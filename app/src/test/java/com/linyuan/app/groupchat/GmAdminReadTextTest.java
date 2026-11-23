package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 管理员只读工具回执的精确值（r525 收口）。 */
public class GmAdminReadTextTest {

    @Test
    public void catalogCopyIsExact() {
        assertEquals("未排（按内置职能规则）", GmAdminReadText.unranked());
        assertEquals("3（0关1轻度2中3高4极高5Ultra）", GmAdminReadText.thinkLevel(3));
        assertEquals("参与讨论", GmAdminReadText.active(true));
        assertEquals("未参与", GmAdminReadText.active(false));
    }

    @Test
    public void discussionAndPlanCopyIsExact() {
        assertEquals("…（原文共 1200 字，要看全用 read_discussion(full=true, seq=7)）",
                GmAdminReadText.truncated(1200, 7));
        assertEquals("没有找到编号 #5 的发言。", GmAdminReadText.noSeq(5));
        assertEquals("（群里还没有发言）", GmAdminReadText.noDiscussion());
        assertEquals("（还没有导出过方案）", GmAdminReadText.noPlans());
        assertEquals("【方案】", GmAdminReadText.planTitle(null));
        assertEquals("【终稿】", GmAdminReadText.planTitle("终稿"));
        assertEquals("（模型：m1）", GmAdminReadText.planModel("m1"));
    }

    @Test
    public void usageCopyIsExact() {
        assertEquals("【当前上下文占用】约 1200 token", GmAdminReadText.usageCurrent(1200));
        assertEquals("（占上限 8000 的 15%）", GmAdminReadText.usageLimit(8000, 15));
        assertEquals("\n【历史累计消耗】9000 token（这是**账单总额**，从讨论开始到现在一共花掉的，"
                        + "与「还能装多少」无关；不要拿它去和上限比）\n\n各专家明细（按累计消耗降序）：\n",
                GmAdminReadText.usageHistory(9000));
        assertEquals("· 小A　发言 3 次　消耗 1200 tok　模型 m1　参与讨论\n",
                GmAdminReadText.usageMember("小A", 3, 1200, "m1", true));
        assertEquals("· 小B　发言 0 次　消耗 0 tok　模型 -　未参与\n",
                GmAdminReadText.usageMember("小B", 0, 0, null, false));
        assertEquals("\n上下文上限 8000 tok", GmAdminReadText.usageLimitLine(8000));
        assertEquals("\n\n（判断「上下文是不是快满了」只看上面的**当前上下文占用**；"
                        + "累计消耗是历史账单。想看某位专家是否在浪费 token，用 read_expert_detail 看逐条明细。）",
                GmAdminReadText.usageFooter());
    }

    @Test
    public void feedbackCopyIsExact() {
        assertEquals("（专家还没有提交反馈）", GmAdminReadText.noFeedback());
        assertEquals("[bug] 小A round 2\n  标题\n  详情\n\n",
                GmAdminReadText.feedbackLine("bug", "小A", "round 2", "标题", "详情"));
        assertEquals("[bug] 小A\n  标题\n\n",
                GmAdminReadText.feedbackLine("bug", "小A", null, "标题", null));
        assertEquals("[bug] 小A\n  标题\n\n",
                GmAdminReadText.feedbackLine("bug", "小A", "", "标题", ""));
    }

    @Test
    public void libraryCopyIsExact() {
        assertEquals("（角色库里没有匹配「前端」的角色。可以换关键词，"
                        + "或直接用 name+roleDesc+prompt 自定义一个。）",
                GmAdminReadText.libraryEmpty("前端"));
        assertEquals("【小A】（本群成员，非内置库角色）\n定位：\n提示词：\n（空）",
                GmAdminReadText.memberRole("小A", null, null));
        assertEquals("【小A】（本群成员，非内置库角色）\n定位：定位\n提示词：\nP",
                GmAdminReadText.memberRole("小A", "定位", "P"));
        assertEquals("（空）", GmAdminReadText.emptyPrompt());
        assertEquals("（角色库里没有叫「x」的角色。用 keyword 模糊找，或 list_experts 看本群成员。）",
                GmAdminReadText.roleNotFound("x"));
        assertEquals("【小A】头像 🐱\n定位：定位\n完整提示词：\nP",
                GmAdminReadText.roleDetail("小A", "🐱", "定位", "P"));
        assertEquals("=== 内置开发角色（3 个）===\n", GmAdminReadText.devHeader(3));
        assertEquals("\n=== 内置专家（2 个）===\n", GmAdminReadText.expertHeader(2));
        assertEquals("\n=== 内置人格（1 个）===\n", GmAdminReadText.personaHeader(1));
        assertEquals("· 小A：描述\n", GmAdminReadText.roleLine("小A", "描述"));
        assertEquals("  提示词：prompt\n", GmAdminReadText.promptLine("prompt"));
        assertEquals("\n共 5 个角色 —— **这就是全量清单**，没有省略任何一位。\n"
                        + "下一步：① 从上面挑出你打算加的人（名字必须一字不差）；"
                        + "② 想看某位的**完整提示词**、判断他会不会干这个活，"
                        + "再调 read_role_library 并传 name=那位角色的名字；"
                        + "③ 看完用 propose_add_member 提交提案。",
                GmAdminReadText.libraryFooter(5));
    }

    @Test
    public void questionsAndProgressCopyIsExact() {
        assertEquals("本群提问账本（**权威数据**，与专家自述不符时一律以此为准）：\n\n",
                GmAdminReadText.questionsHeader());
        assertEquals("【还没被用户回答的：2 条】\n", GmAdminReadText.unansweredHeader(2));
        assertEquals("（无）\n", GmAdminReadText.none());
        assertEquals("1. [小A] 问题\n", GmAdminReadText.questionLine(1, "小A", "问题"));
        assertEquals("\n【已经得到用户回答的】\n", GmAdminReadText.answeredHeader());
        assertEquals("1. [小A] 问题\n   用户回答：回答\n",
                GmAdminReadText.answerLine(1, "小A", "问题", "回答"));
        assertEquals("\n合计：待答 2 条，已回答 1 条。", GmAdminReadText.questionsTotal(2, 1));

        assertEquals("本群讨论进度（**权威数据**，与用户界面上看到的数字同源）：\n\n",
                GmAdminReadText.progressHeader());
        assertEquals("【汇总】参战 3 人 · 已确认 2 人（**全员确认才是讨论结束**）\n",
                GmAdminReadText.progressSummary(3, 2));
        assertEquals("还没确认（1 人）：", GmAdminReadText.notConfirmedHeader(1));
        assertEquals("还没确认：（无，全员已确认）\n", GmAdminReadText.allConfirmed());
        assertEquals("\n【逐人明细】\n", GmAdminReadText.detailHeader());
        assertEquals("· 小A：已确认（第 2 轮）\n", GmAdminReadText.memberLine("小A", 2));
        assertEquals("· 小B：未确认\n", GmAdminReadText.memberLine("小B", 0));
        assertEquals("\n⚠️ 判断依据：确认状态取自**系统登记**（由 confirm_convergence 工具写入，"
                        + "用户界面底部的「✅ 确认 N/M」就是它）。专家发言里说「我认可了 / 我已确认」只代表"
                        + "他**自己以为**确认了 —— 若与上面的登记不符，一律以本工具为准。",
                GmAdminReadText.progressWarn());
        assertEquals("\n⚠️ 用户发的群消息**不会**再自动重置任何人的确认状态（旧规则已废除）。"
                        + "如果用户发了一条重要消息、希望某些专家重新过一遍，"
                        + "用 request_reenroll 把名单写上去（名单以用户说的为准）。",
                GmAdminReadText.progressResetWarn());
    }

    @Test
    public void expertDetailCopyIsExact() {
        assertEquals("全群用量摘要（按累计 token 降序）：\n", GmAdminReadText.usageSummaryHeader());
        assertEquals("· 小A：发言 3 条，累计 1200 token\n",
                GmAdminReadText.usageSummaryLine("小A", 3, 1200, true));
        assertEquals("· 小B：发言 0 条，累计 0 token（未参与）\n",
                GmAdminReadText.usageSummaryLine("小B", 0, 0, false));
        assertEquals("\n提示：用 read_expert_detail 传名字可看某人的逐条明细。",
                GmAdminReadText.detailHint());
        assertEquals("没有叫「x」的专家。用 list_experts 查准确名字。",
                GmAdminReadText.expertNotFound("x"));
        assertEquals("专家「小A」的发言明细：\n", GmAdminReadText.expertDetailHeader("小A"));
        assertEquals("配置：模型=m1，思考档位=2，可联网=是，状态=未参与\n\n",
                GmAdminReadText.expertConfig("m1", 2, true, false));
        assertEquals("#5 [仅思考] 长度=100 字，消耗=1200 token，耗时=3s"
                        + "  ⚠️ **疑似生成异常（内容有大段自我重复）**\n",
                GmAdminReadText.messageLine(5, true, 100, 1200, 3000, true));
        assertEquals("#6 [发言] 长度=10 字，消耗=20 token\n",
                GmAdminReadText.messageLine(6, false, 10, 20, 0, false));
        assertEquals("（这位专家还没有任何发言记录）\n", GmAdminReadText.noMessages());
    }

    @Test
    public void anomaliesCopyIsExact() {
        assertEquals("本群暂无异常记录（说明至今没发生过生成循环 / 工具失败 / 调用失败）。",
                GmAdminReadText.noAnomalies());
        assertEquals("本群异常日志（最新在前，共 3 条，显示最近 2 条）：\n\n",
                GmAdminReadText.anomaliesHeader(3, 2));
        assertEquals("生成循环", GmAdminReadText.kindOf("repeat"));
        assertEquals("循环重跑", GmAdminReadText.kindOf("repeat_retry"));
        assertEquals("工具失败", GmAdminReadText.kindOf("tool_fail"));
        assertEquals("调用失败", GmAdminReadText.kindOf("api_fail"));
        assertEquals("other", GmAdminReadText.kindOf("other"));
        assertEquals("· 11-23 12:00　第2轮　小A　【生成循环】详情\n",
                GmAdminReadText.anomalyLine("11-23 12:00", 2, "小A", "生成循环", "详情"));
        assertEquals("      重复片段开头：abc\n", GmAdminReadText.sampleLine("abc"));
        assertEquals("\n（这些只是历史留痕，不代表当前状态。要看某条发言的完整内容用 read_discussion。）",
                GmAdminReadText.anomaliesFooter());
    }
}