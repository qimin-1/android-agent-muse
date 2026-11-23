package com.linyuan.app.core;

/**
 * 「上下文用量」面板的行名（r582 收口）：四个主项、四个子项与关键词检索注记。
 *
 * <p>只放显示名；合计与剩余量的口径仍在 {@link TokenUsagePlan}。
 */
public final class TokenUsagePlanText {

    private TokenUsagePlanText() {
    }

    public static String systemPrompt() {
        return "系统提示词";
    }

    public static String toolDefs() {
        return "工具定义";
    }

    public static String history() {
        return "对话历史";
    }

    public static String thisMessage() {
        return "本条消息";
    }

    public static String longTermBlock() {
        return "长期记忆块";
    }

    public static String basePromptBlock() {
        return "基础提示词 / 知识库 / 规则";
    }

    public static String awareness() {
        return "手机感知";
    }

    public static String selfBlock() {
        return "自述块";
    }

    public static String keywordOnlyNote() {
        return "（本次知识库只做了关键词检索）";
    }

    public static String calculating() {
        return "计算中";
    }

    public static String requestTotal() {
        return "一次请求合计";
    }

    public static String limitPrefix() {
        return "上限 ";
    }

    public static String remainingPrefix() {
        return "剩余 ";
    }

    public static String lastActual() {
        return "上次请求模型实报";
    }

    public static String noneYet() {
        return " 暂无（还没发过请求）";
    }

    public static String calibrateHint() {
        return "校准估算";
    }

    public static String measuredDuration(long ms) {
        return "用量实测耗时 " + ms + "ms";
    }
}