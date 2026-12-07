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
 * 锁住第 456 轮把 VC_SDIAG 流式诊断日志从 AiClient 搬到 StreamDiagText：
 * 首增量、轮末汇总与两种非真流式告警只能在新类里维护。
 */
public class StreamDiagTextStructureTest {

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
    public void clientDelegatesEveryDiagLine() {
        String src = read("AiClient.java") + "\n" + read("AiStreamIo.java") + "\n" + read("AiDocIo.java")
                + "\n" + read("AiChatStream.java") + "\n" + read("GmSpeakTurn.java");
        assertEquals(13, count(src, "StreamDiagText."));
        String[] gone = {
            "content 首增量 t+",
            "流结束 用时=",
            "请求开始 model=",
            "正文只收到 ",
            "个增量全挤在 ",
            "上游没有分片下发",
            "上游是「批量推」",
            "主动断开连接，保留已生成的 ",
            "本轮输出被 max_tokens 截断",
            "回复被截断（finish_reason=",
            "流在中途断了（",
            "换参数风格重试: ",
            "改为后台探测正确参数",
        };
        for (String text : gone) {
            assertFalse("AiClient must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperStaysPureAndExposesEveryLine() {
        String src = read("StreamDiagText.java");
        assertFalse(src.contains("android."));
        assertFalse(src.contains("JSONObject"));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {"firstContent", "iterationStart", "summary", "fewDeltas", "burstDeltas",
            "pausedKept", "maxTokensCut", "truncated", "streamBroke",
            "reasoningRetry", "reasoningProbe", "groupReasoningRetry", "groupReasoningProbe"};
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