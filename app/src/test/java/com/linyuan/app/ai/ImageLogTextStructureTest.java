package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r472：截图链路诊断日志改走 ImageLogText。 */
public class ImageLogTextStructureTest {

    private static final Path CLIENT = Path.of("src/main/java/com/linyuan/app/ai/AiClient.java");
    private static final Path STREAM = Path.of("src/main/java/com/linyuan/app/ai/AiChatStream.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/ai/ImageLogText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void clientDelegatesEveryImageLog() throws IOException {
        String src = read(CLIENT) + read(STREAM);
        assertEquals(7, count(src, "ImageLogText."));
        String[] gone = {
            "发现截图，准备送进模型: ",
            "图片读取/编码失败，AI 看不到画面: ",
            "工具结果不是合法 JSON，无法取图: ",
            "截图已原生送进主模型 b64len=",
            "主模型附图失败: ",
            "截图走辅助视觉模型 descLen=",
            "辅助视觉模型识图失败: ",
        };
        for (String text : gone) {
            assertFalse("AiClient must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperOwnsEveryImageLog() throws IOException {
        String src = read(HELPER);
        String[] methods = {
            "found", "readFailed", "toolResultNotJson", "attachedToMain",
            "mainAttachFailed", "auxDescribed", "auxFailed",
        };
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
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