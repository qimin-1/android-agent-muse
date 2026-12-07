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
 * 锁住第 454 轮把成员工具返回文案从 AiClient 的五个 handler 搬到 GmToolReplies：
 * handler 只保留判定与状态变更，JSON 文案统一在一个纯类里。
 */
public class GmToolRepliesStructureTest {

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
    public void clientDelegatesAllToolReplies() {
        String src = read("AiClient.java") + "\n" + read("GmSpeakSupport.java")
                + "\n" + read("GmSpeakToolFlow.java");
        assertEquals(16, count(src, "GmToolReplies."));
        String[] gone = {
            "name 参数不能为空",
            "名单里没有叫「",
            "本次发言拉人过多",
            "question 参数不能为空",
            "本轮提问过多",
            "当前环境不支持收敛确认",
            "收敛确认未返回结果",
            "已记为沉默轮次",
            "title 与 detail 不能同时为空",
            "本轮反馈过多",
            "已记录，用户会在「💬 反馈」里看到",
            "该角色没有配置联网工具",
            "{\\\"error\\\":\\\"已取消\\\"}",
        };
        for (String text : gone) {
            assertFalse("AiClient must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void repliesStayPureAndCoverEveryMethod() {
        String src = read("GmToolReplies.java");
        assertFalse(src.contains("android."));
        assertFalse(src.contains("JSONObject"));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {
            "pullEmptyName", "pullNotInList", "pullLimit", "pullAlready", "pullScheduled",
            "askEmpty", "askLimit", "askRecorded", "confirmUnsupported", "confirmNoResult",
            "passRecorded", "reportEmpty", "reportLimit", "reportRecorded",
            "webNotConfigured", "webCanceled",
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