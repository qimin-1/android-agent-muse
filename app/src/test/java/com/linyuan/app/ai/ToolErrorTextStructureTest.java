package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r470：工具失败与参数解析失败文案改走 ToolErrorText。 */
public class ToolErrorTextStructureTest {

    private static final Path CLIENT = Path.of("src/main/java/com/linyuan/app/ai/AiClient.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/ai/ToolErrorText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void clientDelegatesEveryToolErrorText() throws IOException {
        String src = read(CLIENT);
        assertEquals(5, count(src, "ToolErrorText."));
        assertTrue(src.contains("ToolErrorText.unknown()"));
        assertTrue(src.contains("ToolErrorText.executionFailedJson()"));
        assertTrue(src.contains("ToolErrorText.truncatedSuffix()"));
        assertTrue(src.contains("ToolErrorText.badJsonExplanation(raw)"));
        assertTrue(src.contains("ToolErrorText.badJsonJson()"));
        assertFalse(src.contains("\"未知错误\" : message"));
        assertFalse(src.contains("{\\\"error\\\":\\\"工具执行失败\\\"}"));
        assertFalse(src.contains("…（已截断）"));
        assertFalse(src.contains("工具参数不是合法 JSON，这次调用**没有执行**"));
    }

    @Test
    public void helperOwnsEveryToolErrorText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String unknown()"));
        assertTrue(src.contains("public static String executionFailedJson()"));
        assertTrue(src.contains("public static String truncatedSuffix()"));
        assertTrue(src.contains("public static String badJsonExplanation(String raw)"));
        assertTrue(src.contains("public static String badJsonJson()"));
        assertTrue(src.contains("工具参数不是合法 JSON"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String s, String needle) {
        int n = 0;
        int at = 0;
        while ((at = s.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}