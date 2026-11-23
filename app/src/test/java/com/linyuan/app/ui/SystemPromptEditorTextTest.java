package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r600：锁定系统提示词编辑弹窗的四条文案。 */
public class SystemPromptEditorTextTest {

    @Test
    public void titleAndCounter() {
        assertEquals("系统提示词", SystemPromptEditorText.title());
        assertEquals("0 字", SystemPromptEditorText.counter(0));
        assertEquals("123 字", SystemPromptEditorText.counter(123));
    }

    @Test
    public void hintExplainsPurpose() {
        assertEquals("决定 AI 的角色与回答风格。可上下滑动查看和编辑全文。",
                SystemPromptEditorText.hint());
    }

    @Test
    public void placeholderIsAnExample() {
        assertEquals("例如：你是lin渊，回答要简短口语化…", SystemPromptEditorText.placeholder());
    }
}