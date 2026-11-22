package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 工具回复文案的行为测试。 */
public class ToolReplyTextTest {

    @Test
    public void unknownActionKeepsAction() {
        assertEquals("未知 action：foo_bar", ToolReplyText.unknownAction("foo_bar"));
    }

    @Test
    public void unknownActionKeepsNullAsText() {
        assertEquals("未知 action：null", ToolReplyText.unknownAction(null));
    }

    @Test
    public void ambiguousAppKeepsCandidates() {
        assertEquals("「拼多多」匹配到多个应用：A、B。请用**完整名字**或**包名**再调一次 open_app，别用简称。",
                ToolReplyText.ambiguousApp("拼多多", "A、B"));
    }

    @Test
    public void appNotFoundKeepsName() {
        assertEquals("没找到应用「拼多多」，可以先调 list_apps 看完整名字，或直接给包名",
                ToolReplyText.appNotFound("拼多多"));
    }

    @Test
    public void openingAppKeepsName() {
        assertEquals("正在打开 拼多多", ToolReplyText.openingApp("拼多多"));
    }

    @Test
    public void unknownToolIsExact() {
        assertEquals("未知工具", ToolReplyText.unknownTool());
    }

    @Test
    public void noteNotInMainChatIsExact() {
        assertEquals("主对话没有这本笔记（self_note 只属于助手）。",
                ToolReplyText.noteNotInMainChat());
    }

    @Test
    public void memoryLibraryAssistantOnlyIsExact() {
        assertEquals("read_memory_library 只属于助手。",
                ToolReplyText.memoryLibraryAssistantOnly());
    }
}