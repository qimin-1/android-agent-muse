package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 长期记忆整理：第 334 轮从 AiClient 原样搬出的 consolidateMemories 及其请求/解析四步。
 *
 * <p>与 extractMemories 的区别：这里把**全量已有记忆**一起交给模型，让它判断新增/更新/合并，从源头
 * 避免重复；模型只能 add / update / merge，不能删除（删除只由用户操作）。记忆 Key / 地址 / 模型都可
 * 单独配置，没配就回落主对话；HTTP 与 JSON 小工具仍在 AiClient（包内可见），这里不复制第二份。
 */
public final class MemoryConsolidation {

    private MemoryConsolidation() { }

    /**
     * 记忆整理：把一段新对话整理进已有的长期记忆库。
     *
     * 和 extractMemories 的区别（这是这套设计的关键）：
     *   · extractMemories 只看"这一轮对话"，不知道库里已有什么 → 必然重复
     *   · consolidateMemories 把**全量已有记忆**一起给模型，让它判断
     *     是新增、更新某条、还是合并某条 → 从源头避免重复
     *
     * 模型只能 add / update / merge，**不能删除**（删除只由用户操作）。
     *
     * @param existingLines 已有记忆的清单行（每行形如 "123 | 偏好 | content"）
     * @param conversationDump 本次要整理的对话原文（已按时间排好）
     */
    public static ConsolidateResult consolidateMemories(
            AppSettings settings, List<String> existingLines, String conversationDump) {
        ConsolidateResult out = new ConsolidateResult();
        if (settings == null) return out;
        String key = memoryKey(settings);
        if (AiClient.isBlank(key)) return out;
        String base = memoryBase(settings);
        String endpoint = AiClient.endpointFor(base, "/chat/completions");

        String prompt = MemoryConsolidatePrompt.build(existingLines, conversationDump);

        HttpURLConnection connection = null;
        try {
            JSONObject body = buildConsolidateBody(settings, base, prompt);

            connection = openConsolidateConnection(endpoint, key, settings);
            writeConsolidateRequest(connection, body);

            int code = connection.getResponseCode();
            if (code >= 400) {
                out.error = "HTTP " + code;
                return out;
            }
            return parseConsolidateResponse(AiClient.readAll(connection.getInputStream()), out);
        } catch (Exception e) {
            out.error = e.getMessage() == null ? e.toString() : e.getMessage();
            return out;
        } finally {
            if (connection != null) try { connection.disconnect(); } catch (Exception ignored) { }
        }
    }

    private static JSONObject buildConsolidateBody(AppSettings settings, String base, String prompt) throws Exception {
        JSONArray messages = new JSONArray();

            messages.put(new JSONObject().put("role", "system")
                    .put("content", "You are the keeper of the long-term memory. Return a JSON object only, and nothing else."));
            messages.put(new JSONObject().put("role", "user").put("content", prompt));

            JSONObject body = new JSONObject();
            body.put("model", AiClient.isBlank(memoryModel(settings)) ? "qwen-plus" : memoryModel(settings).trim());
            body.put("messages", messages);
            body.put("stream", false);
            // 默认 11 万（用户 2026-10-18 定：输出上限默认值一律 11 万）。
            // 注意 max_tokens 是**思考 + 正文**共享的额度：思考档位一开（用户设备上是"极高"），
            // 3000 这种小额度会被思考吃光，正文只剩几十个字符 —— 实测过 content_len=24，
            // 于是模型交不出 JSON、整理判定失败。所以这个值不能小。
            body.put("max_tokens", settings.memoryExtractMaxTokens > 0 ? settings.memoryExtractMaxTokens : 110000);
            body.put("temperature", settings.memoryExtractTemperature > 0 ? settings.memoryExtractTemperature : 0.1);
            // 记忆整理思考档位（用户 2026-10-13；0=关，与改动前一致）。
            // 关档不写任何字段——这些端点原本就没有 thinking 参数；
            // 开档才用协商器挑写法，失败会被 try/catch 兜住不影响主流程。
            if (settings.memoryThinkLevel >= ReasoningNegotiator.LEVEL_LOW) {
                try { ReasoningNegotiator.applyReasoning(body, base, memoryModel(settings), settings.memoryThinkLevel, 0); }
                catch (Exception ignored) { }
            }
        return body;
    }

    private static HttpURLConnection openConsolidateConnection(String endpoint, String key, AppSettings settings) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 120000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + key.trim());
        return connection;
    }

    private static void writeConsolidateRequest(HttpURLConnection connection, JSONObject body) throws Exception {
            OutputStream output = connection.getOutputStream();
            output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();
    }

    private static ConsolidateResult parseConsolidateResponse(String responseText, ConsolidateResult out) throws Exception {
            JSONObject root = new JSONObject(responseText);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                out.error = MemoryConsolidationText.emptyResponse();
                return out;
            }
            JSONObject firstMessage = choices.getJSONObject(0).optJSONObject("message");
            if (firstMessage == null) {
                out.error = MemoryConsolidationText.badStructure();
                return out;
            }
            String contentStr = firstMessage.optString("content", "").trim();

            int objStart = contentStr.indexOf('{');
            int objEnd = contentStr.lastIndexOf('}');
            if (objStart < 0 || objEnd <= objStart) {
                out.error = MemoryConsolidationText.notJson();
                return out;
            }
            JSONObject obj = new JSONObject(contentStr.substring(objStart, objEnd + 1));
            JSONArray ops = obj.optJSONArray("ops");
            if (ops == null) {
                out.ok = true;
                return out;
            }
            MemoryOpsParser.parse(obj, out.ops, out.entities);
            out.ok = true;
            return out;
    }


    public static class ConsolidateResult {
        public boolean ok = false;
        public String error = "";
        public final List<MemoryOpsParser.MemoryOp> ops = new ArrayList<>();
        public final List<MemoryOpsParser.EntityOp> entities = new ArrayList<>();
    }

    /** 记忆整理用的 baseUrl：单独配了就用单独的，否则回落主对话。*/
    static String memoryBase(AppSettings s) {
        if (s != null && !AiClient.isBlank(s.memoryBaseUrl)) return s.memoryBaseUrl.trim();
        return AiClient.chatBase(s);
    }

    /** 记忆整理用的 key：单独配了就用单独的，否则回落主对话。*/
    static String memoryKey(AppSettings s) {
        if (s != null && !AiClient.isBlank(s.memoryApiKey)) return s.memoryApiKey.trim();
        return AiClient.chatKey(s);
    }

    /** 记忆整理用的模型名：单独配了就用单独的，否则回落主对话。*/
    static String memoryModel(AppSettings s) {
        if (s != null && !AiClient.isBlank(s.memoryModel)) return s.memoryModel.trim();
        return AiClient.chatModel(s);
    }
}
