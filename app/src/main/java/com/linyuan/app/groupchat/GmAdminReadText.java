package com.linyuan.app.groupchat;

/**
 * Report lines for the group admin's read-only tools (r525).
 *
 * <p>Every line here is what the admin model sees: catalog rows, usage bills, the
 * question ledger, convergence progress, per-expert details and anomaly logs.
 * Keeping the exact wording in one pure class means the whole report can be
 * asserted on the JVM instead of by reading a chat transcript.
 */
public final class GmAdminReadText {

    private GmAdminReadText() { }

    public static String unranked() {
        return "未排（按内置职能规则）";
    }

    public static String thinkLevel(int level) {
        return level + "（0关1轻度2中3高4极高5Ultra）";
    }

    public static String active(boolean on) {
        return on ? "参与讨论" : "未参与";
    }

    public static String truncated(int length, long seq) {
        return "…（原文共 " + length + " 字，要看全用 read_discussion(full=true, seq=" + seq + ")）";
    }

    public static String noSeq(long seq) {
        return "没有找到编号 #" + seq + " 的发言。";
    }

    public static String noDiscussion() {
        return "（群里还没有发言）";
    }

    public static String noPlans() {
        return "（还没有导出过方案）";
    }

    public static String planTitle(String title) {
        return "【" + (title == null ? "方案" : title) + "】";
    }

    public static String planModel(String model) {
        return "（模型：" + model + "）";
    }

    public static String usageCurrent(int used) {
        return "【当前上下文占用】约 " + used + " token";
    }

    public static String usageLimit(int limit, int pct) {
        return "（占上限 " + limit + " 的 " + pct + "%）";
    }

    public static String usageHistory(long total) {
        return "\n【历史累计消耗】" + total + " token（这是**账单总额**，从讨论开始到现在一共花掉的，"
                + "与「还能装多少」无关；不要拿它去和上限比）\n\n各专家明细（按累计消耗降序）：\n";
    }

    public static String usageMember(String name, int msgs, long tokens, String model, boolean active) {
        return "· " + name
                + "　发言 " + msgs + " 次"
                + "　消耗 " + tokens + " tok"
                + "　模型 " + (model == null ? "-" : model)
                + "　" + active(active) + "\n";
    }

    public static String usageLimitLine(int limit) {
        return "\n上下文上限 " + limit + " tok";
    }

    public static String usageFooter() {
        return "\n\n（判断「上下文是不是快满了」只看上面的**当前上下文占用**；"
                + "累计消耗是历史账单。想看某位专家是否在浪费 token，用 read_expert_detail 看逐条明细。）";
    }

    public static String noFeedback() {
        return "（专家还没有提交反馈）";
    }

    public static String feedbackLine(String category, String author, String context,
                                      String title, String detail) {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(category).append("] ").append(author)
                .append(context == null || context.isEmpty() ? "" : " " + context)
                .append("\n  ").append(title);
        if (detail != null && !detail.isEmpty()) {
            sb.append("\n  ").append(detail);
        }
        sb.append("\n\n");
        return sb.toString();
    }

    public static String libraryEmpty(String keyword) {
        return "（角色库里没有匹配「" + keyword + "」的角色。可以换关键词，"
                + "或直接用 name+roleDesc+prompt 自定义一个。）";
    }

    public static String memberRole(String name, String desc, String prompt) {
        return "【" + name + "】（本群成员，非内置库角色）\n"
                + "定位：" + (desc == null ? "" : desc) + "\n"
                + "提示词：\n" + (prompt == null ? emptyPrompt() : prompt);
    }

    public static String emptyPrompt() {
        return "（空）";
    }

    public static String roleNotFound(String name) {
        return "（角色库里没有叫「" + name + "」的角色。用 keyword 模糊找，"
                + "或 list_experts 看本群成员。）";
    }

    public static String roleDetail(String name, String avatar, String desc, String prompt) {
        return "【" + name + "】头像 " + avatar + "\n定位：" + desc + "\n完整提示词：\n" + prompt;
    }

    public static String devHeader(int count) {
        return "=== 内置开发角色（" + count + " 个）===\n";
    }

    public static String expertHeader(int count) {
        return "\n=== 内置专家（" + count + " 个）===\n";
    }

    public static String personaHeader(int count) {
        return "\n=== 内置人格（" + count + " 个）===\n";
    }

    public static String roleLine(String name, String desc) {
        return "· " + name + "：" + desc + "\n";
    }

    public static String promptLine(String prompt) {
        return "  提示词：" + prompt + "\n";
    }

    public static String libraryFooter(int total) {
        return "\n共 " + total + " 个角色 —— **这就是全量清单**，没有省略任何一位。\n"
                + "下一步：① 从上面挑出你打算加的人（名字必须一字不差）；"
                + "② 想看某位的**完整提示词**、判断他会不会干这个活，"
                + "再调 read_role_library 并传 name=那位角色的名字；"
                + "③ 看完用 propose_add_member 提交提案。";
    }

    public static String questionsHeader() {
        return "本群提问账本（**权威数据**，与专家自述不符时一律以此为准）：\n\n";
    }

    public static String unansweredHeader(int count) {
        return "【还没被用户回答的：" + count + " 条】\n";
    }

    public static String none() {
        return "（无）\n";
    }

    public static String questionLine(int index, String asker, String question) {
        return index + ". [" + asker + "] " + question + "\n";
    }

    public static String answeredHeader() {
        return "\n【已经得到用户回答的】\n";
    }

    public static String answerLine(int index, String asker, String question, String answer) {
        return index + ". [" + asker + "] " + question + "\n"
                + "   用户回答：" + answer + "\n";
    }

    public static String questionsTotal(int unanswered, int answered) {
        return "\n合计：待答 " + unanswered + " 条，已回答 " + answered + " 条。";
    }

    public static String progressHeader() {
        return "本群讨论进度（**权威数据**，与用户界面上看到的数字同源）：\n\n";
    }

    public static String progressSummary(int active, int confirmed) {
        return "【汇总】参战 " + active + " 人 · 已确认 " + confirmed
                + " 人（**全员确认才是讨论结束**）\n";
    }

    public static String notConfirmedHeader(int count) {
        return "还没确认（" + count + " 人）：";
    }

    public static String allConfirmed() {
        return "还没确认：（无，全员已确认）\n";
    }

    public static String detailHeader() {
        return "\n【逐人明细】\n";
    }

    public static String memberLine(String name, int confirmedRound) {
        return "· " + name + "："
                + (confirmedRound > 0 ? ("已确认（第 " + confirmedRound + " 轮）") : "未确认")
                + "\n";
    }

    public static String progressWarn() {
        return "\n⚠️ 判断依据：确认状态取自**系统登记**（由 confirm_convergence 工具写入，"
                + "用户界面底部的「✅ 确认 N/M」就是它）。专家发言里说「我认可了 / 我已确认」只代表"
                + "他**自己以为**确认了 —— 若与上面的登记不符，一律以本工具为准。";
    }

    public static String progressResetWarn() {
        return "\n⚠️ 用户发的群消息**不会**再自动重置任何人的确认状态（旧规则已废除）。"
                + "如果用户发了一条重要消息、希望某些专家重新过一遍，"
                + "用 request_reenroll 把名单写上去（名单以用户说的为准）。";
    }

    public static String usageSummaryHeader() {
        return "全群用量摘要（按累计 token 降序）：\n";
    }

    public static String usageSummaryLine(String name, int msgs, long tokens, boolean active) {
        return "· " + name + "：发言 " + msgs
                + " 条，累计 " + tokens + " token"
                + (active ? "" : "（未参与）") + "\n";
    }

    public static String detailHint() {
        return "\n提示：用 read_expert_detail 传名字可看某人的逐条明细。";
    }

    public static String expertNotFound(String name) {
        return "没有叫「" + name + "」的专家。用 list_experts 查准确名字。";
    }

    public static String expertDetailHeader(String name) {
        return "专家「" + name + "」的发言明细：\n";
    }

    public static String expertConfig(String model, int thinkLevel, boolean canSearch, boolean active) {
        return "配置：模型=" + model
                + "，思考档位=" + thinkLevel
                + "，可联网=" + (canSearch ? "是" : "否")
                + "，状态=" + active(active) + "\n\n";
    }

    public static String messageLine(long seq, boolean thought, int length, int tokens,
                                     long durationMs, boolean suspicious) {
        StringBuilder sb = new StringBuilder();
        sb.append("#").append(seq)
                .append(thought ? " [仅思考]" : " [发言]")
                .append(" 长度=").append(length).append(" 字")
                .append("，消耗=").append(tokens).append(" token");
        if (durationMs > 0) {
            sb.append("，耗时=").append(durationMs / 1000).append("s");
        }
        if (suspicious) {
            sb.append("  ⚠️ **疑似生成异常（内容有大段自我重复）**");
        }
        sb.append("\n");
        return sb.toString();
    }

    public static String noMessages() {
        return "（这位专家还没有任何发言记录）\n";
    }

    public static String noAnomalies() {
        return "本群暂无异常记录（说明至今没发生过生成循环 / 工具失败 / 调用失败）。";
    }

    public static String anomaliesHeader(int total, int shown) {
        return "本群异常日志（最新在前，共 " + total + " 条，显示最近 " + shown + " 条）：\n\n";
    }

    public static String kindOf(String kind) {
        if ("repeat".equals(kind)) {
            return "生成循环";
        }
        if ("repeat_retry".equals(kind)) {
            return "循环重跑";
        }
        if ("tool_fail".equals(kind)) {
            return "工具失败";
        }
        if ("api_fail".equals(kind)) {
            return "调用失败";
        }
        return kind;
    }

    public static String anomalyLine(String date, int round, String member, String kind, String detail) {
        return "· " + date + "　第" + round + "轮　" + member + "　【" + kind + "】" + detail + "\n";
    }

    public static String sampleLine(String sample) {
        return "      重复片段开头：" + sample + "\n";
    }

    public static String anomaliesFooter() {
        return "\n（这些只是历史留痕，不代表当前状态。要看某条发言的完整内容用 read_discussion。）";
    }
}