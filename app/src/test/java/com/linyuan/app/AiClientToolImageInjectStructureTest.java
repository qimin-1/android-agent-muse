package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 227 轮对 AiClient.injectToolImageIfAny 的拆分：原来 55 行里连做「结果空守卫 → 取图路径 →
 * 读图编码 → 主模型直传 → 辅助视觉模型描述 → 两处失败兜底」，现在主方法只分支、四个 helper 各管一段。
 *
 * <p>截图注入决定「模型能不能真的看见屏幕」：工具结果不是 JSON 要记 `VC_IMG` 并放弃；读图失败要留一条
 * 英文说明不让模型瞎猜；主模型直传成功必须立即返回、失败要落回辅助视觉；两条失败路径都不能抛出去。
 */
public class AiClientToolImageInjectStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SIG =
            "    static void injectToolImageIfAny(AppSettings settings, JSONArray messages, String toolResult) {";

    private static final String SIG_PATH =
            "    private static String toolImagePathFromResult(String toolResult) {";

    private static final String SIG_NOTE = "    private static void appendUserNote(JSONArray messages, String content) {";

    private static final String SIG_MAIN_MODEL =
            "    private static boolean attachImageToMainModel(JSONArray messages, String b64) {";

    private static final String SIG_DESCRIBE =
            "    private static void describeImageForTool(JSONArray messages, AppSettings settings, String b64, String p) {";

    private static final String[] MAIN = {
            "if (toolResult == null || toolResult.isEmpty()) {",
            "return;",
            "}",
            "if (messages == null) {",
            "return;",
            "}",
            "String path = toolImagePathFromResult(toolResult);",
            "if (path == null || path.trim().isEmpty()) {",
            "return;",
            "}",
            "final String p = path.trim();",
            "android.util.Log.i(\"VC_IMG\", ImageLogText.found(p));",
            "String b64 = fileToBase64Jpeg(p, 1024, 80);",
            "if (b64 == null) {",
            "android.util.Log.w(\"VC_IMG\", ImageLogText.readFailed(p));",
            "appendUserNote(messages, \"(The screenshot was saved to \" + p + \", but reading the image data failed — you cannot see the screen.)\");",
            "return;",
            "}",
            "if (settings != null && settings.visionUseMainModel && attachImageToMainModel(messages, b64)) {",
            "return;",
            "}",
            "describeImageForTool(messages, settings, b64, p);",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                List<String> all = new ArrayList<String>(readLines(f));
                all.addAll(readLines(new File(f.getParentFile(), "AiChatStream.java")));
                return cache = all;
            }
            dir = dir.getParentFile();
        }
        fail("AiClient.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyBranchesAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("injectToolImageIfAny must stay small (was 55 lines): " + b.size(), b.size() <= 26);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerParsesOrDescribes() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not parse JSON", all.contains("new JSONObject(toolResult)"));
        assertFalse("main must not describe images", all.contains("describeImage("));
        assertFalse("main must not build multimodal messages", all.contains("multimodalUserMessage("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PATH, SIG_NOTE, SIG_MAIN_MODEL, SIG_DESCRIBE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void pathHelperKeepsJsonGuardAndLog() {
        String b = bodyText(SIG_PATH);
        assertTrue(b.contains("JSONObject o = new JSONObject(toolResult);"));
        assertTrue(b.contains("return o.optString(AiClient.KEY_VISION_IMAGE, \"\");"));
        assertTrue(b.contains("VC_IMG\", ImageLogText.toolResultNotJson(t.getMessage()));"));
        assertTrue(b.contains("return null;"));
    }

    @Test
    public void noteHelperSwallowsFailures() {
        String b = bodyText(SIG_NOTE);
        assertTrue(b.contains("messages.put(new JSONObject().put(\"role\", \"user\").put(\"content\", content));"));
        assertTrue(b.contains("} catch (Throwable ignored) { }"));
    }

    @Test
    public void mainModelHelperReturnsTrueOnlyOnSuccess() {
        String b = bodyText(SIG_MAIN_MODEL);
        assertTrue(b.contains("Base your answer/judgment on what you actually see; "));
        assertTrue(b.contains("do not describe the screen contents from guesswork."));
        assertTrue(b.contains("VC_IMG\", ImageLogText.attachedToMain(b64.length()));"));
        assertTrue(b.contains("return true;"));
        assertTrue(b.contains("VC_IMG\", ImageLogText.mainAttachFailed(t));"));
        assertTrue(b.contains("return false;"));
    }

    @Test
    public void describeHelperKeepsFallbackNote() {
        String b = bodyText(SIG_DESCRIBE);
        assertTrue(b.contains("This is a screenshot of a phone screen. Describe its contents in detail"));
        assertTrue(b.contains("(desc == null ? \"(description failed)\" : desc)"));
        assertTrue(b.contains("VC_IMG\", ImageLogText.auxDescribed(desc == null ? 0 : desc.length()));"));
        assertTrue(b.contains("VC_IMG\", ImageLogText.auxFailed(t));"));
        assertTrue(b.contains("appendUserNote(messages, \"(The screenshot was saved to \" + p"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("AiClient.java not found");
    }
}