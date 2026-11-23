package com.linyuan.app.ui;

/**
 * 系统提示词整屏编辑弹窗的标题、字数、说明与占位提示（r600 收口）。
 */
public final class SystemPromptEditorText {

    private SystemPromptEditorText() {
    }

    public static String title() {
        return "系统提示词";
    }

    public static String counter(int chars) {
        return chars + " 字";
    }

    public static String hint() {
        return "决定 AI 的角色与回答风格。可上下滑动查看和编辑全文。";
    }

    public static String placeholder() {
        return "例如：你是lin渊，回答要简短口语化…";
    }
}