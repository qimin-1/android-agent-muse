package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 上下文压缩提示词的纯字符串契约：六段结构、合并规则、前缀说明。
 *
 * <p>这段提示词决定「压缩后另一个 AI 能不能接着干」——漏掉某一段，或把旧摘要丢了，
 * 压缩后的会话就会失忆。提示词本身不含逻辑，用字符串断言把结构钉住即可。
 */
public class CompactionPromptTest {

    @Test
    public void systemPromptLaysOutAllSixSections() {
        String p = CompactionPrompt.systemPrompt();
        assertTrue(p.contains("## User intent"));
        assertTrue(p.contains("## Completed"));
        assertTrue(p.contains("## Errors & corrections"));
        assertTrue(p.contains("## In progress"));
        assertTrue(p.contains("## To do"));
        assertTrue(p.contains("## Key information"));
    }

    @Test
    public void systemPromptKeepsTheHardRules() {
        String p = CompactionPrompt.systemPrompt();
        assertTrue("禁止编造", p.contains("Never fabricate"));
        assertTrue("不得改写原意", p.contains("Never change the original meaning"));
        assertTrue("按会话语言输出", p.contains("Output in the language of the conversation"));
        assertTrue("保留代码/路径/原始报错", p.contains("do not translate or rewrite"));
        assertTrue("只要六段", p.contains("Output only the six sections"));
        assertTrue("先分析再输出", p.contains("[Analysis steps]"));
    }

    @Test
    public void mergeInstructionIsEmptyWithoutAPriorSummary() {
        assertEquals("", CompactionPrompt.mergeInstruction(null));
        assertEquals("", CompactionPrompt.mergeInstruction(""));
        assertEquals("", CompactionPrompt.mergeInstruction("   \n\t "));
    }

    @Test
    public void mergeInstructionCarriesTheOldSummaryAndTheRules() {
        String merged = CompactionPrompt.mergeInstruction("  旧摘要：用户要求只改前端  ");
        assertTrue(merged.startsWith("\n\n[Existing summary"));
        assertTrue("旧摘要要去掉两端空白后整段带进来", merged.contains("旧摘要：用户要求只改前端"));
        assertFalse("不能把两端的空白原样搬进来", merged.contains("  旧摘要"));
        assertTrue(merged.contains("Merge requirements"));
        assertTrue("新会话覆盖冲突项", merged.contains("the **new conversation** wins"));
        assertTrue("已完成项要挪段", merged.contains("Move finished items"));
        assertTrue(merged.contains("may be dropped"));
    }

    @Test
    public void summaryPrefixMarksTheBlockAsSystemGenerated() {
        String prefix = CompactionPrompt.summaryPrefix();
        assertTrue(prefix.contains("compressed summary"));
        assertTrue(prefix.contains("not the user's words"));
        assertTrue(prefix.endsWith("\n\n"));
    }
}