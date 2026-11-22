package com.linyuan.app.core;

/** 上下文用量面板的纯拼装：分项、总量与剩余额度。 */
public final class ContextUsageText {

    private ContextUsageText() { }

    public static String build(int order, int orderCap, int episode, int episodeCap,
                               int judge, int judgeCap, int self, int selfCap,
                               int shortTerm, int shortCap, int total,
                               int contextLimit, int percent) {
        StringBuilder sb = new StringBuilder();
        sb.append("这个助手自己的三本记忆 + 自述 + 这一段对话，都算在这里。\n\n");
        sb.append("\uD83D\uDDC2 序（偏好/规则/技能）: ").append(Fmt.num(order))
                .append(" / ").append(Fmt.num(orderCap)).append(" tok\n");
        sb.append("\uD83D\uDCCB 事（做过的事与结果）: ").append(Fmt.num(episode))
                .append(" / ").append(Fmt.num(episodeCap)).append(" tok\n");
        sb.append("\u2696\uFE0F 判（判断与规则变更）: ").append(Fmt.num(judge))
                .append(" / ").append(Fmt.num(judgeCap)).append(" tok\n");
        sb.append("\uD83E\uDE9E 自述（私人笔记）: ").append(Fmt.num(self))
                .append(" / ").append(Fmt.num(selfCap)).append(" tok\n");
        sb.append("\uD83D\uDCAC 这段对话: ").append(Fmt.num(shortTerm))
                .append(" / ").append(Fmt.num(shortCap)).append(" tok\n\n");
        sb.append("总占用: ").append(Fmt.num(total)).append(" / ").append(Fmt.num(contextLimit))
                .append(" tok（").append(percent).append("%）\n");
        sb.append("剩余可用: ").append(Fmt.num(Math.max(0, contextLimit - total))).append(" tok\n");
        return sb.toString();
    }
}
