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
 * 锁住第 334 轮把长期记忆整理从 AiClient 搬进 ai/MemoryConsolidation：consolidateMemories（全量已有记忆
 * 一起给模型，只允许 add/update/merge）与请求体/建连/写请求/解析四步，另加记忆专用 base/key/model 回落。
 *
 * <p>契约：没配记忆 Key 直接返回空结果；HTTP 4xx 只记「HTTP n」不抛；max_tokens 默认 11 万、温度 0.1；
 * 思考档位低于 LOW 不写任何 thinking 字段；返回缺 choices / 缺 message / 不是 JSON 各有原文错误；
 * ops 缺失算成功；记忆地址/Key/模型单独配了就用，否则回落主对话。
 */
public class MemoryConsolidationStructureTest {

    private static final String AI_REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String MEM_REL = "src/main/java/com/linyuan/app/ai/MemoryConsolidation.java";

    private static final String SIG_CONS = "    public static ConsolidateResult consolidateMemories(";

    private static final String SIG_BODY =
            "    private static JSONObject buildConsolidateBody(AppSettings settings, String base, String prompt) throws Exception {";

    private static final String SIG_CONN =
            "    private static HttpURLConnection openConsolidateConnection(String endpoint, String key, AppSettings settings) throws Exception {";

    private static final String SIG_WRITE =
            "    private static void writeConsolidateRequest(HttpURLConnection connection, JSONObject body) throws Exception {";

    private static final String SIG_PARSE =
            "    private static ConsolidateResult parseConsolidateResponse(String responseText, ConsolidateResult out) throws Exception {";

    private static final String SIG_RESULT = "    public static class ConsolidateResult {";

    private static final String SIG_MBASE = "    static String memoryBase(AppSettings s) {";

    private static final String SIG_MKEY = "    static String memoryKey(AppSettings s) {";

    private static final String SIG_MMODEL = "    static String memoryModel(AppSettings s) {";

    private static List<String> cacheAi;

    private static List<String> cacheMem;

    private static synchronized List<String> aiLines() {
        if (cacheAi == null) cacheAi = readLines(AI_REL);
        return cacheAi;
    }

    private static synchronized List<String> memLines() {
        if (cacheMem == null) cacheMem = readLines(MEM_REL);
        return cacheMem;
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
        String first = lines.get(decl);
        if (first.contains("{") && first.contains("}")) return first;
        int open = decl;
        while (open < lines.size() && !lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void aiClientNoLongerHoldsConsolidation() {
        String all = String.join("\n", aiLines());
        assertFalse(all.contains("class ConsolidateResult"));
        assertFalse(all.contains("consolidateMemories("));
        assertFalse(all.contains("memoryBase("));
        assertFalse(all.contains("buildConsolidateBody("));
    }

    @Test
    public void aiClientWidensOnlyChatTripleForFallback() {
        String all = String.join("\n", aiLines());
        assertTrue(all.contains("    static String chatBase(AppSettings s) { return pick(s.chatBaseUrl, s.baseUrl); }"));
        assertTrue(all.contains("    static String chatKey(AppSettings s) { return pick(s.chatApiKey, s.apiKey); }"));
        assertTrue(all.contains("    static String chatModel(AppSettings s) { return pick(s.chatModel, s.model); }"));
    }

    @Test
    public void classKeepsPipelineOrder() {
        List<String> m = memLines();
        int prev = -1;
        for (String sig : new String[]{SIG_CONS, SIG_BODY, SIG_CONN, SIG_WRITE, SIG_PARSE,
                SIG_RESULT, SIG_MBASE, SIG_MKEY, SIG_MMODEL}) {
            int p = at(m, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", m).contains("public final class MemoryConsolidation {"));
    }

    @Test
    public void mainKeepsGuardsAndErrorContract() {
        String b = body(memLines(), SIG_CONS);
        assertTrue(b.contains("ConsolidateResult out = new ConsolidateResult();"));
        assertTrue(b.contains("if (settings == null) return out;"));
        assertTrue(b.contains("String key = memoryKey(settings);"));
        assertTrue(b.contains("if (AiClient.isBlank(key)) return out;"));
        assertTrue(b.contains("String endpoint = AiClient.endpointFor(base, \"/chat/completions\");"));
        assertTrue(b.contains("String prompt = MemoryConsolidatePrompt.build(existingLines, conversationDump);"));
        assertTrue(b.contains("out.error = \"HTTP \" + code;"));
        assertTrue(b.contains("return parseConsolidateResponse(AiClient.readAll(connection.getInputStream()), out);"));
        assertTrue(b.contains("out.error = e.getMessage() == null ? e.toString() : e.getMessage();"));
    }

    @Test
    public void bodyKeepsDefaultsAndReasoningGate() {
        String b = body(memLines(), SIG_BODY);
        assertTrue(b.contains("\"You are the keeper of the long-term memory. Return a JSON object only, and nothing else.\""));
        assertTrue(b.contains("body.put(\"model\", AiClient.isBlank(memoryModel(settings)) ? \"qwen-plus\" : memoryModel(settings).trim());"));
        assertTrue(b.contains("body.put(\"max_tokens\", settings.memoryExtractMaxTokens > 0 ? settings.memoryExtractMaxTokens : 110000);"));
        assertTrue(b.contains("body.put(\"temperature\", settings.memoryExtractTemperature > 0 ? settings.memoryExtractTemperature : 0.1);"));
        assertTrue(b.contains("if (settings.memoryThinkLevel >= ReasoningNegotiator.LEVEL_LOW) {"));
        assertTrue(b.contains("ReasoningNegotiator.applyReasoning(body, base, memoryModel(settings), settings.memoryThinkLevel, 0);"));
    }

    @Test
    public void connectionAndWriteKeepTimeouts() {
        String conn = body(memLines(), SIG_CONN);
        assertTrue(conn.contains("connection.setRequestMethod(\"POST\");"));
        assertTrue(conn.contains("settings.connectTimeout > 0 ? settings.connectTimeout : 20000"));
        assertTrue(conn.contains("settings.readTimeout > 0 ? settings.readTimeout : 120000"));
        assertTrue(conn.contains("connection.setRequestProperty(\"Authorization\", \"Bearer \" + key.trim());"));
        String write = body(memLines(), SIG_WRITE);
        assertTrue(write.contains("output.write(body.toString().getBytes(StandardCharsets.UTF_8));"));
        assertTrue(write.contains("output.flush();"));
        assertTrue(write.contains("output.close();"));
    }

    @Test
    public void parserKeepsThreeErrorsAndOpsTolerance() {
        String b = body(memLines(), SIG_PARSE);
        assertTrue(b.contains("out.error = MemoryConsolidationText.emptyResponse();"));
        assertTrue(b.contains("out.error = MemoryConsolidationText.badStructure();"));
        assertTrue(b.contains("out.error = MemoryConsolidationText.notJson();"));
        assertTrue(b.contains("int objStart = contentStr.indexOf('{');"));
        assertTrue(b.contains("int objEnd = contentStr.lastIndexOf('}');"));
        assertTrue(b.contains("if (ops == null) {"));
        assertTrue(b.contains("MemoryOpsParser.parse(obj, out.ops, out.entities);"));
        assertTrue(b.contains("out.ok = true;"));
    }

    @Test
    public void memoryFallbacksPreferDedicatedConfig() {
        String base = body(memLines(), SIG_MBASE);
        assertTrue(base.contains("if (s != null && !AiClient.isBlank(s.memoryBaseUrl)) return s.memoryBaseUrl.trim();"));
        assertTrue(base.contains("return AiClient.chatBase(s);"));
        String key = body(memLines(), SIG_MKEY);
        assertTrue(key.contains("if (s != null && !AiClient.isBlank(s.memoryApiKey)) return s.memoryApiKey.trim();"));
        assertTrue(key.contains("return AiClient.chatKey(s);"));
        String model = body(memLines(), SIG_MMODEL);
        assertTrue(model.contains("if (s != null && !AiClient.isBlank(s.memoryModel)) return s.memoryModel.trim();"));
        assertTrue(model.contains("return AiClient.chatModel(s);"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{AI_REL, MEM_REL}) {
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