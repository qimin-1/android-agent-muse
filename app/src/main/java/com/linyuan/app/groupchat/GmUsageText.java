package com.linyuan.app.groupchat;

/**
 * 群聊用量面板的标题、汇总、成员条与上下文明细文案（r549 收口）。
 *
 * <p>这一面板把「本群累计 / 每个模型 / 每个角色 / 实时上下文」四层数字拼成句子；分片文案
 * （前缀、括号、箭头）都从这里取，避免 `append` 链各写一份。
 */
public final class GmUsageText {

    private GmUsageText() {
    }

    public static String liveFollowOn() {
        return "实时跟随已开（每 3 秒刷新）";
    }

    public static String title(String roomTitle) {
        return "📊 用量统计 · " + (roomTitle == null ? "群聊" : roomTitle);
    }

    public static String refreshButton() {
        return "🔄 刷新";
    }

    public static String liveLabel() {
        return "实时";
    }

    public static String emptyMembers() {
        return "这个群还没有成员。";
    }

    public static String modelUnsetLong() {
        return "(未设模型)";
    }

    public static String modelUnsetShort() {
        return "(未设)";
    }

    public static String totalSummary(String tokens, int msgs, int models) {
        return "本群累计消耗 " + tokens
                + " · 发言 " + msgs + " 次 · 涉及 " + models + " 个模型";
    }

    public static String poolLabel(String tokens) {
        return "📚 共享讨论 " + tokens;
    }

    public static String memberStat(String tokens, long msgs, long roles, long percent) {
        return "消耗 " + tokens + "  ·  发言 " + msgs + " 次  ·  "
                + roles + " 个角色在用   ·  占本群 " + percent + "%";
    }

    public static String roleHeadCollapsed() {
        return "👥 各角色明细  ▾";
    }

    public static String roleHeadToggle(boolean show) {
        return "👥 各角色明细  " + (show ? "▴" : "▾");
    }

    public static String roleName(String avatar, String name, boolean active) {
        return (avatar == null ? "" : avatar) + " " + name + (active ? "" : "（待命）");
    }

    public static String contextRealtime(String realtime, String limit, int pct) {
        return "📊 实时上下文占用 " + realtime
                + "　/　上限 " + limit
                + "（" + pct + "%）";
    }

    // ==== 上下文明细的分片 ====

    public static String contextSharedPrefix() {
        return "　├ 共享讨论 ";
    }

    public static String contextSharedSuffix() {
        return "（各角色相同）\n";
    }

    public static String contextOwnPrefix() {
        return "　└ 它自己 ";
    }

    public static String contextBasePrefix() {
        return "（基础提示词 ";
    }

    public static String contextToolsPrefix() {
        return " + 资料 ";
    }

    public static String contextOriginPrefix() {
        return "，其中原文 ";
    }

    public static String contextConclusionPrefix() {
        return " + 结论 ";
    }

    public static String contextCapPrefix(long wan) {
        return "；资料额度共 " + wan + " 万）";
    }

    public static String contextCompressedNote() {
        return "\n　　（该角色已把原始资料压成结论，原文不再注入）";
    }

    // ==== 角色脚注 ====

    public static String tokenCardTitle() {
        return "token 消耗用量";
    }

    public static String msgCountSuffix(int msgs) {
        return "（累计 · 发言 " + msgs + " 次）";
    }
}