package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 331 轮把图片识别集群从 AiClient 搬进 ai/AiVisionClient：fileToBase64Jpeg（采样→缩放→JPEG→Base64）
 * 与 describeImage / buildVisionBody / postVisionRequest / parseVisionResponse。
 *
 * <p>契约：默认视觉地址 https://dashscope.aliyuncs.com/compatible-mode/v1、默认模型 shijue、max_tokens 1000、非流式；没配视觉 Key 直接
 * 报「没有配置图片识别 API Key」；接口缺 choices / 缺 message / 空正文各有原文报错；图片压缩失败记 VC_IMG 并
 * 返回 null，位图必须回收。
 */
public class AiVisionClientStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String VIS_REL = "src/main/java/com/linyuan/app/ai/AiVisionClient.java";

    private static final String AI_IMAGE = "    public static String fileToBase64Jpeg(String path, int maxSide, int quality) {";

    private static final String AI_DESCRIBE = "    public static String describeImage(AppSettings settings, String base64Png, String userPrompt) throws Exception {";

    private static final String VIS_IMAGE = "    public static String fileToBase64Jpeg(String path, int maxSide, int quality) {";

    private static final String VIS_DESCRIBE = "    public static String describeImage(AppSettings settings, String base64Png, String userPrompt) throws Exception {";

    private static List<String> cacheAi;

    private static List<String> cacheVis;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> visLines() {
        if (cacheVis == null) cacheVis = readLines(VIS_REL);
        return cacheVis;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void aiClientKeepsTwoDelegates() {
        List<String> a = aiLines();
        assertEquals("return AiVisionClient.fileToBase64Jpeg(path, maxSide, quality);", body(a, AI_IMAGE).trim());
        assertEquals("return AiVisionClient.describeImage(settings, base64Png, userPrompt);", body(a, AI_DESCRIBE).trim());
        String all = String.join("\n", a);
        assertFalse("describe prompt must have moved", all.contains("Describe the contents of this image in detail. Answer in Chinese."));
        assertFalse("vision model default must have moved", all.contains("\"shijue\""));
        assertFalse("vision key error must have moved", all.contains("没有配置图片识别 API Key，请在设置页填写"));
        assertFalse(all.contains("private static JSONObject buildVisionBody("));
        assertFalse("不再有 private 版本", all.contains("    private static String parseVisionResponse("));
        // 主对话的多模态消息（multimodalUserMessage）仍属于 AiClient，别把它也搬走。
        assertTrue(all.contains(".put(\"url\", \"data:image/png;base64,\" + imageBase64Png.trim())"));
    }

    @Test
    public void aiClientWidensOnlySafeOptString() {
        String all = String.join("\n", aiLines());
        assertTrue(all.contains("    static String safeOptString(JSONObject obj, String key) {"));
    }

    @Test
    public void visionKeepsAllFiveInOrder() {
        List<String> v = visLines();
        int prev = -1;
        for (String sig : new String[]{
                VIS_IMAGE,
                VIS_DESCRIBE,
                "    static JSONObject buildVisionBody(AppSettings settings, String base64Png, String userPrompt) throws Exception {",
                "    private static void postVisionRequest(HttpURLConnection connection, AppSettings settings, JSONObject body) throws Exception {",
                "    static String parseVisionResponse(String responseText) throws Exception {",
        }) {
            int p = at(v, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", v).contains("public final class AiVisionClient {"));
    }

    @Test
    public void imageCompressionKeepsSamplingAndRecycle() {
        String b = body(visLines(), VIS_IMAGE);
        assertTrue(b.contains("probe.inJustDecodeBounds = true;"));
        assertTrue(b.contains("while (probe.outWidth / (sample * 2) >= maxSide || probe.outHeight / (sample * 2) >= maxSide) {"));
        assertTrue(b.contains("opts.inSampleSize = sample;"));
        assertTrue(b.contains("float k = Math.min((float) maxSide / w, (float) maxSide / h);"));
        assertTrue(b.contains("scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out);"));
        assertTrue(b.contains("java.util.Base64.getEncoder().encodeToString(out.toByteArray());"));
        assertTrue(b.contains("Log.w(\"VC_IMG\", \"fileToBase64Jpeg 失败: \" + t);"));
        assertTrue(b.contains("try { if (scaled != null && scaled != bmp) scaled.recycle(); } catch (Throwable ignored) { }"));
        assertTrue(b.contains("try { if (bmp != null) bmp.recycle(); } catch (Throwable ignored) { }"));
    }

    @Test
    public void describeKeepsDefaultsAndErrors() {
        String b = body(visLines(), VIS_DESCRIBE);
        assertTrue(b.contains("if (settings == null || AiClient.isBlank(settings.visionApiKey)) {"));
        assertTrue(b.contains("没有配置图片识别 API Key，请在设置页填写"));
        assertTrue(b.contains("String base = AiClient.isBlank(settings.visionBaseUrl) ? \"https://dashscope.aliyuncs.com/compatible-mode/v1\" : settings.visionBaseUrl.trim();"));
        assertTrue(b.contains("String endpoint = AiClient.endpointFor(base, \"/chat/completions\");"));
        assertTrue(b.contains("String responseText = AiClient.readAll(input);"));
        assertTrue(b.contains("throw new RuntimeException(\"HTTP \" + code + \" \" + AiClient.safeSnippet(responseText));"));
    }

    @Test
    public void bodyAndParseKeepLiterals() {
        String body = body(visLines(), "    static JSONObject buildVisionBody(AppSettings settings, String base64Png, String userPrompt) throws Exception {");
        assertTrue(body.contains("Describe the contents of this image in detail. Answer in Chinese."));
        assertTrue(body.contains("body.put(\"model\", AiClient.isBlank(settings.visionModel) ? \"shijue\" : settings.visionModel.trim());"));
        assertTrue(body.contains("body.put(\"max_tokens\", 1000);"));
        String parse = body(visLines(), "    static String parseVisionResponse(String responseText) throws Exception {");
        assertTrue(parse.contains("图片识别接口没有返回 choices"));
        assertTrue(parse.contains("图片识别接口没有返回 message"));
        assertTrue(parse.contains("String text = AiClient.safeOptString(message, \"content\").trim();"));
        assertTrue(parse.contains("图片识别接口返回了空内容"));
    }

    @Test
    public void visionHasNoState() {
        String all = String.join("\n", visLines());
        assertFalse(all.contains("private final "));
        assertTrue(all.contains("private AiVisionClient() { }"));
        assertTrue(all.contains("AiClient.isBlank("));
        assertTrue(all.contains("AiClient.endpointFor("));
        assertTrue(all.contains("AiClient.readAll("));
        assertTrue(all.contains("AiClient.safeSnippet("));
        assertFalse("must not duplicate helpers", all.contains("static boolean isBlank("));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, VIS_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}