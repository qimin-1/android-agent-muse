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
 * 锁住第 210 轮对 AiClient.describeImage 的拆分：原来 61 行里连做「Key 守卫 → 拼端点 → 拼多模态请求体 →
 * POST → 判 4xx → 解 choices/message/content」，现在主方法只留守卫、端点、三次调用与三条分支。
 *
 * <p>这是「主模型不收图时换辅助视觉模型」的末端：默认模型 shijue、max_tokens 1000、单图 data URL、
 * 缺 choices / 缺 message / 空正文三种错误文案都要保留，否则上层 fallback 会误判成网络错误。
 */
public class AiClientDescribeImageStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiVisionClient.java";

    private static final String SIG =
            "    public static String describeImage(AppSettings settings, String base64Png, String userPrompt) throws Exception {";

    private static final String SIG_BODY =
            "    static JSONObject buildVisionBody(AppSettings settings, String base64Png, String userPrompt) throws Exception {";

    private static final String SIG_POST =
            "    private static void postVisionRequest(HttpURLConnection connection, AppSettings settings, JSONObject body) throws Exception {";

    private static final String SIG_PARSE = "    static String parseVisionResponse(String responseText) throws Exception {";

    private static final String[] MAIN = {
            "if (settings == null || AiClient.isBlank(settings.visionApiKey)) {",
            "throw new RuntimeException(\"没有配置图片识别 API Key，请在设置页填写\");",
            "}",
            "String base = AiClient.isBlank(settings.visionBaseUrl) ? \"https://dashscope.aliyuncs.com/compatible-mode/v1\" : settings.visionBaseUrl.trim();",
            "String endpoint = AiClient.endpointFor(base, \"/chat/completions\");",
            "JSONObject body = buildVisionBody(settings, base64Png, userPrompt);",
            "HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();",
            "try {",
            "postVisionRequest(connection, settings, body);",
            "int code = connection.getResponseCode();",
            "InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();",
            "String responseText = AiClient.readAll(input);",
            "if (code >= 400) {",
            "throw new RuntimeException(\"HTTP \" + code + \" \" + AiClient.safeSnippet(responseText));",
            "}",
            "return parseVisionResponse(responseText);",
            "} finally {",
            "connection.disconnect();",
            "}",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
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
    public void mainOnlyGuardsCallsAndParses() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("describeImage must stay small (was 61 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTheBodyOrParses() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build items", all.contains("contentArr.put("));
        assertFalse("main must not read choices", all.contains("optJSONArray(\"choices\")"));
        assertFalse("main must not set headers", all.contains("setRequestProperty("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BODY, SIG_POST, SIG_PARSE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void bodyKeepsDefaultPromptModelAndLimits() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("Describe the contents of this image in detail. Answer in Chinese."));
        assertTrue(b.contains("\"data:image/png;base64,\" + base64Png"));
        assertTrue(b.contains("body.put(\"model\", AiClient.isBlank(settings.visionModel) ? \"shijue\" : settings.visionModel.trim());"));
        assertTrue(b.contains("body.put(\"stream\", false);"));
        assertTrue(b.contains("body.put(\"max_tokens\", 1000);"));
        assertTrue(b.contains("messages.put(new JSONObject().put(\"role\", \"user\").put(\"content\", contentArr));"));
    }

    @Test
    public void postKeepsVisionTimeoutsAndBearer() {
        String b = bodyText(SIG_POST);
        assertTrue(b.contains("connection.setRequestMethod(\"POST\");"));
        assertTrue(b.contains("settings.connectTimeout > 0 ? settings.connectTimeout : 60000"));
        assertTrue(b.contains("settings.readTimeout > 0 ? settings.readTimeout : 120000"));
        assertTrue(b.contains("connection.setRequestProperty(\"Authorization\", \"Bearer \" + settings.visionApiKey.trim());"));
        assertTrue(b.contains("output.write(body.toString().getBytes(StandardCharsets.UTF_8));"));
    }

    @Test
    public void parserKeepsThreeDistinctErrors() {
        String b = bodyText(SIG_PARSE);
        assertTrue(b.contains("if (choices == null || choices.length() == 0) {"));
        assertTrue(b.contains("图片识别接口没有返回 choices"));
        assertTrue(b.contains("图片识别接口没有返回 message"));
        assertTrue(b.contains("String text = AiClient.safeOptString(message, \"content\").trim();"));
        assertTrue(b.contains("图片识别接口返回了空内容"));
        assertTrue(b.contains("return text;"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    if (text.contains("\r\n")) {
                        assertEquals("no bare LF lines allowed next to CRLF",
                                text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                    } else {
                        assertFalse("AiClient.java must not mix CR into an LF file", text.contains("\r"));
                    }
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