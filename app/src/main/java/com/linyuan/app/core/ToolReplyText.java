package com.linyuan.app.core;

/** 工具调用返回给模型看的固定文案。 */
public final class ToolReplyText {

    private ToolReplyText() { }

    public static String unknownAction(String action) {
        return "未知 action：" + action;
    }

    public static String ambiguousApp(String app, String candidates) {
        return "「" + app + "」匹配到多个应用：" + candidates
                + "。请用**完整名字**或**包名**再调一次 open_app，别用简称。";
    }

    public static String appNotFound(String app) {
        return "没找到应用「" + app + "」，可以先调 list_apps 看完整名字，或直接给包名";
    }

    public static String openingApp(String app) {
        return "正在打开 " + app;
    }

    public static String unknownTool() {
        return "未知工具";
    }

    public static String noteNotInMainChat() {
        return "主对话没有这本笔记（self_note 只属于助手）。";
    }

    public static String memoryLibraryAssistantOnly() {
        return "read_memory_library 只属于助手。";
    }
}