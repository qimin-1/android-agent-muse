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
 * 锁住第 228 轮对 AiClient.distillUserPersona（8 参重载）的拆分：原来 59 行里连做「base/endpoint →
 * 蒸馏提示词 → 消息 → 请求体（含思考档位）→ HTTP POST → 状态码 → 响应解析（含思考分隔符）」，现在主方法
 * 只拼消息并三段调用。
 *
 * <p>人格蒸馏走非流式一次性请求：60s 连接 / 300s 读取、温度 0.3、上限 110000、默认关思考；开档位时
 * 必须删掉 `enable_thinking` 再应用推理参数；响应缺 choices/message/内容都要报错；思考混写时要只取
 * `<｜end▁of▁thinking｜>` 之后的部分。
 */
public class AiClientPersonaDistillStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String DECL_FIRST =
            "    public static String distillUserPersona(String personaModel, String personaBaseUrl, String personaApiKey,";

    private static final String SIG_BODY =
            "    static JSONObject buildPersonaDistillBody(String personaModel, String base, JSONArray messages,";

    private static final String SIG_POST =
            "    private static String postPersonaDistill(String endpoint, String personaApiKey, String bodyJson) throws Exception {";

    private static final String SIG_PARSE =
            "    static String parsePersonaDistillResponse(String responseText) throws Exception {";

    private static final String[] MAIN = {
            "String base = isBlank(personaBaseUrl) ? \"https://dashscope.aliyuncs.com/compatible-mode/v1\" : personaBaseUrl.trim();",
            "String endpoint = endpointFor(base, \"/chat/completions\");",
            "String sysPrompt = PersonaLibrary.buildDistillPrompt(privateCount, groupCount, previousPersona);",
            "JSONArray messages = new JSONArray();",
            "messages.put(new JSONObject().put(\"role\", \"system\").put(\"content\", sysPrompt));",
            "messages.put(new JSONObject().put(\"role\", \"user\").put(\"content\", dialogueText));",
            "JSONObject body = buildPersonaDistillBody(personaModel, base, messages, thinkLevel);",
            "return parsePersonaDistillResponse(postPersonaDistill(endpoint, personaApiKey, body.toString()));",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                List<String> all = new ArrayList<String>(readLines(f));
                all.addAll(readLines(new File(f.getParentFile(), "PersonaDistillClient.java")));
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

    private static int distillDecl(List<String> lines, boolean withThink) {
        for (int i = 0; i + 2 < lines.size(); i++) {
            if (lines.get(i).equals(DECL_FIRST) && lines.get(i + 2).contains("int thinkLevel") == withThink) {
                return i;
            }
        }
        fail("distillUserPersona declaration not found (withThink=" + withThink + ")");
        return -1;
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

    private static int personaDecl(List<String> lines) {
        String sig = "    static String distill(String personaModel, String personaBaseUrl, String personaApiKey,";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) return i;
        }
        fail("PersonaDistillClient.distill not found");
        return -1;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyBuildsMessagesAndCallsThreeSteps() {
        List<String> lines = sourceLines();
        List<String> b = bodyAt(lines, personaDecl(lines));
        assertTrue("distillUserPersona must stay small (was 59 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerOpensConnections() {
        List<String> lines = sourceLines();
        String all = String.join("\n", bodyAt(lines, personaDecl(lines)));
        assertFalse("main must not open HTTP", all.contains("openConnection()"));
        assertFalse("main must not parse choices", all.contains("optJSONArray(\"choices\")"));
        assertFalse("main must not hold the thinking separator", all.contains("endThink"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int main = personaDecl(lines);
        int body = signatureAt(lines, SIG_BODY);
        int post = signatureAt(lines, SIG_POST);
        int parse = signatureAt(lines, SIG_PARSE);
        assertTrue("body builder must follow the main method", body > main);
        assertTrue("post must follow the body builder", post > body);
        assertTrue("parse must follow post", parse > post);
    }

    @Test
    public void sevenArgOverloadStillDefaultsThinkLevelToZero() {
        List<String> lines = sourceLines();
        int idx = distillDecl(lines, false);
        assertTrue(lines.get(idx + 4).contains("privateCount, groupCount, 0);"));
    }

    @Test
    public void bodyKeepsDefaultsAndThinkGate() {
        String b = bodyText(SIG_BODY);
        assertTrue(b.contains("isBlank(personaModel) ? \"deepseek-v4-flash-0731\" : personaModel.trim()"));
        assertTrue(b.contains("body.put(\"stream\", false);"));
        assertTrue(b.contains("body.put(\"temperature\", 0.3);"));
        assertTrue(b.contains("body.put(\"max_tokens\", 110000);"));
        assertTrue(b.contains("body.put(\"enable_thinking\", false);"));
        assertTrue(b.contains("if (thinkLevel >= ReasoningNegotiator.LEVEL_LOW) {"));
        assertTrue(b.contains("body.remove(\"enable_thinking\");"));
        assertTrue(b.contains("ReasoningNegotiator.applyReasoning(body, base, personaModel, thinkLevel, 0);"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void postKeepsTimeoutsAuthAndErrorCheck() {
        String b = bodyText(SIG_POST);
        assertTrue(b.contains("connection.setConnectTimeout(60000);"));
        assertTrue(b.contains("connection.setReadTimeout(300000);"));
        assertTrue(b.contains("connection.setRequestProperty(\"Content-Type\", \"application/json\");"));
        assertTrue(b.contains("Bearer \" + (isBlank(personaApiKey) ? \"\" : personaApiKey.trim())"));
        assertTrue(b.contains("bodyJson.getBytes(StandardCharsets.UTF_8)"));
        assertTrue(b.contains("int code = connection.getResponseCode();"));
        assertTrue(b.contains("code >= 400 ? connection.getErrorStream() : connection.getInputStream()"));
        assertTrue(b.contains(
                "throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(responseText)));"));
        assertTrue(b.contains("connection.disconnect();"));
        assertTrue(b.contains("return responseText;"));
    }

    @Test
    public void parseKeepsThreeGuardsAndThinkingSplit() {
        String b = bodyText(SIG_PARSE);
        assertTrue(b.contains("throw new RuntimeException(AiResponseErrors.missingChoices())"));
        assertTrue(b.contains("throw new RuntimeException(AiResponseErrors.missingMessage())"));
        assertTrue(b.contains("String content = safeOptString(message, \"content\").trim();"));
        assertTrue(b.contains("final String endThink = \"<｜end▁of▁thinking｜>\";"));
        assertTrue(b.contains("content = content.substring(et + endThink.length()).trim();"));
        assertTrue(b.contains("throw new RuntimeException(AiResponseErrors.distillEmpty())"));
        assertTrue(b.contains("return content;"));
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