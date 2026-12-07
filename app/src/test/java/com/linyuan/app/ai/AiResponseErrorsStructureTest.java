package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 455 轮把响应解析/HTTP/流式错误文案从 AiClient 搬到 AiResponseErrors：
 * 解析失败、鉴权失败与超长/临时故障建议只能在新类里维护。
 */
public class AiResponseErrorsStructureTest {

    private static final String ROOT = "src/main/java/com/linyuan/app/ai/";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String read(String name) {
        try {
            return new String(Files.readAllBytes(find(ROOT + name).toPath()),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void clientDelegatesEveryFailureText() {
        String src = read("AiClient.java") + "\n" + read("GmSpeakSupport.java")
                + "\n" + read("AiStreamIo.java") + "\n" + read("AiDocIo.java")
                + "\n" + read("AiHttpIo.java") + "\n" + read("AiChatStream.java")
                + "\n" + read("AiChatSync.java") + "\n" + read("AiChatCore.java")
                + "\n" + read("PersonaDistillClient.java");
        assertEquals(21, count(src, "AiResponseErrors."));
        String[] gone = {
            "接口没有返回 choices",
            "接口没有返回 message",
            "接口返回了空内容",
            "汇总没有返回内容",
            "蒸馏没有返回内容",
            "鉴权失败",
            "docStreamErrorAdvice",
            "这次是**输入太长**",
            "上游账号侧的临时故障",
        };
        for (String text : gone) {
            assertFalse("AiClient must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperStaysPureAndCoversEveryBranch() {
        String src = read("AiResponseErrors.java");
        assertFalse(src.contains("android."));
        assertFalse(src.contains("JSONObject"));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {
            "missingChoices", "missingMessage", "docEmpty", "emptyReply", "distillEmpty",
            "httpError", "authError", "upstreamError", "upstreamErrorWithAdvice", "advice",
        };
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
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