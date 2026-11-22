package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 人格蒸馏提示文案的行为测试。 */
public class PersonaActionTextTest {

    @Test
    public void distillingIsExact() {
        assertEquals("正在蒸馏中…", PersonaActionText.distilling());
    }

    @Test
    public void startIsExact() {
        assertEquals("开始蒸馏（分析你的所有对话）…", PersonaActionText.start());
    }

    @Test
    public void tooFewIsExact() {
        assertEquals("对话太少（少于 5 条），暂时无法判断你是什么样的人",
                PersonaActionText.tooFew());
    }

    @Test
    public void doneKeepsBothCounts() {
        assertEquals("蒸馏完成（分析了 2 条单聊 + 3 条群聊）",
                PersonaActionText.done(2, 3));
    }

    @Test
    public void autoDistillOnIsExact() {
        assertEquals("已开启自动蒸馏", PersonaActionText.autoDistill(true));
    }

    @Test
    public void autoDistillOffIsExact() {
        assertEquals("已关闭自动蒸馏", PersonaActionText.autoDistill(false));
    }

    @Test
    public void doneKeepsZeroCounts() {
        assertEquals("蒸馏完成（分析了 0 条单聊 + 0 条群聊）",
                PersonaActionText.done(0, 0));
    }

    @Test
    public void failedKeepsMessage() {
        assertEquals("蒸馏失败：boom", PersonaActionText.failed("boom"));
    }

    @Test
    public void failedKeepsNullAsText() {
        assertEquals("蒸馏失败：null", PersonaActionText.failed(null));
    }

    @Test
    public void noProfilePromptIsExact() {
        assertEquals("还没有人格档案，先点「立即蒸馏」",
                PersonaActionText.noProfilePrompt());
    }
}