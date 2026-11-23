package com.linyuan.app.ui;

/**
 * 「最终提示词预览」弹窗的文案（r578 收口）：生成中占位、顶部说明四行、复制按钮与两种回执、页脚统计。
 *
 * <p>页脚把字数、token 估算与「只做关键词检索」的提示合成一段；说明区四行按原顺序拼接。
 */
public final class PromptPreviewText {

    private PromptPreviewText() {
    }

    public static String generating() {
        return "（正在生成预览…）";
    }

    public static String title() {
        return "最终发给 AI 的提示词";
    }

    public static String noteHead() {
        return "下面是这条 system 消息的完整内容（AI 每次回复都会收到它）。\n";
    }

    public static String noteExact() {
        return "· 精确：时间 / 语言要求 / 你的提示词 / 长期记忆（13 个维度）/ 工具规则\n";
    }

    public static String noteApprox() {
        return "· 近似：知识库检索结果取决于你当时问的那句，这里用最近一条消息试检索";
    }

    public static String noteNoHistory() {
        return "（还没有历史消息，所以看不到）";
    }

    public static String noteFooter() {
        return "· 本页只是预览，不影响任何已保存的数据";
    }

    public static String copyButton() {
        return "复制全文";
    }

    public static String generatingToast() {
        return "还在生成，稍等一下";
    }

    public static String copiedToast(int chars) {
        return "已复制（" + chars + " 字）";
    }

    public static String footer(int chars, int tokens, boolean keywordOnly) {
        return "\n\n————————————\n"
                + "（共 " + chars + " 字，约 " + tokens + " token"
                + (keywordOnly ? "；知识库这一项本次只做了关键词检索（预览不发网络请求）" : "")
                + "。以上为纯文本预览。）";
    }
}