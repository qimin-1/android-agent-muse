package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r578：锁定提示词预览的占位、说明、复制回执与页脚。 */
public class PromptPreviewTextTest {

    @Test
    public void chrome() {
        assertEquals("（正在生成预览…）", PromptPreviewText.generating());
        assertEquals("最终发给 AI 的提示词", PromptPreviewText.title());
        assertEquals("复制全文", PromptPreviewText.copyButton());
    }

    @Test
    public void notes() {
        assertEquals("下面是这条 system 消息的完整内容（AI 每次回复都会收到它）。\n",
                PromptPreviewText.noteHead());
        assertEquals("· 精确：时间 / 语言要求 / 你的提示词 / 长期记忆（13 个维度）/ 工具规则\n",
                PromptPreviewText.noteExact());
        assertEquals("· 近似：知识库检索结果取决于你当时问的那句，这里用最近一条消息试检索",
                PromptPreviewText.noteApprox());
        assertEquals("（还没有历史消息，所以看不到）", PromptPreviewText.noteNoHistory());
        assertEquals("· 本页只是预览，不影响任何已保存的数据", PromptPreviewText.noteFooter());
    }

    @Test
    public void copyFlow() {
        assertEquals("还在生成，稍等一下", PromptPreviewText.generatingToast());
        assertEquals("已复制（12 字）", PromptPreviewText.copiedToast(12));
    }

    @Test
    public void footerVariants() {
        assertEquals("\n\n————————————\n（共 100 字，约 80 token。以上为纯文本预览。）",
                PromptPreviewText.footer(100, 80, false));
        assertEquals("\n\n————————————\n（共 100 字，约 80 token"
                        + "；知识库这一项本次只做了关键词检索（预览不发网络请求）"
                        + "。以上为纯文本预览。）",
                PromptPreviewText.footer(100, 80, true));
    }
}