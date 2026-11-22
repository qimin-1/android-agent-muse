package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r388：工具调用/返回行改走 GmText 的两个纯函数。 */
public class GroupChatManagerToolLinesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path TEXT =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesBothToolLines() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmText.toolCallLine(name, argSummary)"));
        assertTrue(src.contains("GmText.toolResultLine(name, resultSummary)"));
        assertFalse(src.contains("\"调用 \" + name"));
        assertFalse(src.contains("append(\"调用 \").append(name)"));
        assertFalse(src.contains("\"✅ \" + name + \" 返回\""));
        assertFalse(src.contains("append(\"✅ \").append(name).append(\" 返回\")"));
    }

    @Test
    public void gmTextOwnsBothFormats() throws IOException {
        String src = read(TEXT);
        assertTrue(src.contains("static String toolCallLine(String name, String argSummary)"));
        assertTrue(src.contains("static String toolResultLine(String name, String resultSummary)"));
        assertTrue(src.contains("\"调用 \" + name"));
        assertTrue(src.contains("\"✅ \" + name + \" 返回\""));
        assertTrue(src.contains("（\" + argSummary + \"）"));
        assertTrue(src.contains("：\" + resultSummary"));
        assertFalse(src.contains("import android."));
    }
}