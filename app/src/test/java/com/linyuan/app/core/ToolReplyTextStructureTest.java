package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r448：工具回复文案改走 ToolReplyText。 */
public class ToolReplyTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path PHONE = Path.of("src/main/java/com/linyuan/app/PhoneToolHosts.java");
    /** L-011：工具派发外提到 ToolDispatchPanel。 */
    private static final Path TOOLS = Path.of("src/main/java/com/linyuan/app/ToolDispatchPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/ToolReplyText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesToolReplyTexts() throws IOException {
        String src = read(ACTIVITY) + read(TOOLS) + read(PHONE);
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText.unknownAction(action));"));
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText.ambiguousApp(app, "
                        + "lastAmbiguousApps));"));
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText.appNotFound(app));"));
        assertEquals(1, count(src,
                "toolOk(com.linyuan.app.core.ToolReplyText.openingApp(app));"));
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText.unknownTool());"));
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText.noteNotInMainChat());"));
        assertEquals(1, count(src,
                "toolErr(com.linyuan.app.core.ToolReplyText."
                        + "memoryLibraryAssistantOnly());"));

        assertFalse(src.contains("\"未知 action：\" + action"));
        assertFalse(src.contains("\"「\" + app + \"」匹配到多个应用：\""));
        assertFalse(src.contains("\"没找到应用「\" + app + \"」"));
        assertFalse(src.contains("\"正在打开 \" + app"));
        assertFalse(src.contains("\"未知工具\""));
        assertFalse(src.contains("\"主对话没有这本笔记（self_note 只属于助手）。\""));
        assertFalse(src.contains("\"read_memory_library 只属于助手。\""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String unknownAction(String action)"));
        assertTrue(src.contains("public static String ambiguousApp(String app, String candidates)"));
        assertTrue(src.contains("public static String appNotFound(String app)"));
        assertTrue(src.contains("public static String openingApp(String app)"));
        assertTrue(src.contains("public static String unknownTool()"));
        assertTrue(src.contains("public static String noteNotInMainChat()"));
        assertTrue(src.contains("public static String memoryLibraryAssistantOnly()"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}