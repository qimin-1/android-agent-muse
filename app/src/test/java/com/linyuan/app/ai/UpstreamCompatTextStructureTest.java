package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** 锁住 r480：上游兼容降级与自我纠正文案只在 UpstreamCompatText 维护。 */
public class UpstreamCompatTextStructureTest {

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10; dir = dir.getParentFile(), i++) {
            if (dir == null) break;
            File f = new File(dir, rel);
            if (f.isFile()) return f;
        }
        fail(rel + " not found");
        return null;
    }

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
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

    @Test
    public void clientDelegatesEveryCompatLine() {
        String src = read("src/main/java/com/linyuan/app/ai/AiClient.java")
                + "\n" + read("src/main/java/com/linyuan/app/ai/GmSpeakSupport.java")
                + "\n" + read("src/main/java/com/linyuan/app/ai/AiStreamIo.java")
                + "\n" + read("src/main/java/com/linyuan/app/ai/AiDocIo.java");
        assertEquals(8, count(src, "UpstreamCompatText."));
        String[] gone = {
            "最终答复里仍有伪造工具记录行",
            "轮数用光仍无正文 → 撤掉工具带资料再要一次结论",
            "撤工具重问失败: ",
            "上游拒绝 stream_options，摘掉后重发: ",
            "中转不接受 stream_options，摘掉重试（用量回退为估算）: HTTP ",
            "端点拒绝 tools 参数，本轮降级为纯对话: HTTP ",
            "检测到『只说不做』(非流式，第 ",
            "检测到退化重复：",
        };
        for (String text : gone) {
            assertFalse("AiClient must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperStaysPureAndExposesEveryLine() {
        String src = read("src/main/java/com/linyuan/app/ai/UpstreamCompatText.java");
        assertFalse(src.contains("android."));
        assertFalse(src.contains("JSONObject"));
        String[] methods = {"forgedLinesCleared", "noContentFallback", "retryWithoutToolsFailed",
            "streamOptionsRejected", "relayStreamOptionsRejected", "toolsRejected",
            "lazyNudge", "groupRepeat"};
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
    }
}