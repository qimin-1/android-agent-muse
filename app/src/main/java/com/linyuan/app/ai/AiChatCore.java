package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.MemoryExtractor;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static com.linyuan.app.ai.AiClient.chatBase;
import static com.linyuan.app.ai.AiClient.chatKey;
import static com.linyuan.app.ai.AiClient.chatModel;
import static com.linyuan.app.ai.AiClient.endpointFor;
import static com.linyuan.app.ai.AiClient.isBlank;
import static com.linyuan.app.ai.AiClient.multimodalUserMessage;
import static com.linyuan.app.ai.AiClient.readAll;
import static com.linyuan.app.ai.AiClient.safeOptString;
import static com.linyuan.app.ai.AiClient.safeSnippet;
import static com.linyuan.app.ai.AiClient.stripMarkers;
import static com.linyuan.app.ai.AiClient.thinkingLevelOf;
import static com.linyuan.app.ai.AiClient.timeLineForPrompt;

/**
 * V3-032：无工具的单轮对话、直连入口与简单 POST。
 *
 * <p>从 AiClient 外提：长期记忆拼段、系统提示词、messages 组装、chatDirect 的参数默认值。
 * 公开签名不变，AiClient 只保留转发。
 */
final class AiChatCore {

    private AiChatCore() {
    }

    static AiClient.ChatResult chat(AppSettings settings, String userText,
                                   List<String> memories, List<AppDatabase.MessageItem> history,
                                   String imageBase64Png) throws Exception {
        if (settings == null || "mock".equals(settings.mode) || isBlank(chatKey(settings))) {
            return new AiClient.ChatResult(MemoryExtractor.mockReply(userText, memories), "");
        }

        String base = chatBase(settings);
        String endpoint = endpointFor(base, "/chat/completions");

        StringBuilder memoryBlock = buildChatMemoryBlock(settings, memories);
        String systemPrompt = buildChatSystemText(settings, memoryBlock);
        JSONArray messages = buildPlainChatMessages(systemPrompt, userText, history, imageBase64Png);

        JSONObject body = ChatBody.build(chatModel(settings), messages, false,
                settings.maxTokens, settings.temperature, settings.topP);
        if (settings != null) {
            body.put("frequency_penalty", settings.frequencyPenalty);
            body.put("presence_penalty", settings.presencePenalty);
        }

        ReasoningNegotiator.applyReasoning(body, chatBase(settings), chatModel(settings),
                thinkingLevelOf(settings), 0);

        return AiHttpIo.postChatHttp(settings, endpoint, body);
    }

    /** 把长期记忆与常驻指示拼成提示词里的记忆段（记忆关闭时为空）。 */
    private static StringBuilder buildChatMemoryBlock(AppSettings settings, List<String> memories) {
        StringBuilder memoryBlock = new StringBuilder();
        if (settings != null && settings.memoryEnabled && memories != null) {
            for (String memory : memories) {
                if (memory != null && !memory.trim().isEmpty()) {
                    memoryBlock.append("- ").append(memory.trim()).append("\n");
                }
            }
        }
        if (settings != null && settings.memoryEnabled && !isBlank(settings.memoryPinnedNotes)) {
            memoryBlock.append("\n[User's standing instructions]\n").append(settings.memoryPinnedNotes.trim()).append("\n");
        }
        return memoryBlock;
    }

    /** 拼最后发给模型的系统提示词：人格正文 + 时间行 + 记忆段。 */
    private static String buildChatSystemText(AppSettings settings, StringBuilder memoryBlock) {
        String userPrompt = isBlank(settings.systemPrompt)
                ? "你是lin渊。回答要短、口语化、适合朗读，通常1-3句话。回答里不要出现markdown。"
                : settings.systemPrompt.trim();
        String systemPrompt = timeLineForPrompt() + userPrompt;
        if (settings != null && settings.memoryEnabled) {
            systemPrompt += "\nLong-term memories on file:\n" + (memoryBlock.length() == 0 ? "(none)" : memoryBlock);
        }
        return systemPrompt;
    }

    /** 拼 messages：system + 历史（去掉标记、跳过空正文）+ 本轮用户消息（可带图）。 */
    private static JSONArray buildPlainChatMessages(String systemPrompt, String userText,
                                                    List<AppDatabase.MessageItem> history,
                                                    String imageBase64Png) throws Exception {
        List<AppDatabase.MessageItem> recentHistory = new ArrayList<>();
        if (history != null && !history.isEmpty()) {
            int start = 0;
            for (int i = start; i < history.size(); i++) {
                recentHistory.add(history.get(i));
            }
        }

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        for (AppDatabase.MessageItem item : recentHistory) {
            String role = "user".equals(item.role) ? "user" : "assistant";
            String content = stripMarkers(item.content);
            if (!content.isEmpty()) {
                messages.put(new JSONObject().put("role", role).put("content", content));
            }
        }
        messages.put(multimodalUserMessage(userText, imageBase64Png));
        return messages;
    }

    static AiClient.ChatResult direct(String baseUrl, String apiKey, String model,
                                      String systemPrompt, List<AppDatabase.MessageItem> history,
                                      String userText, JSONArray tools, int maxIterations,
                                      AiClient.ToolHandler handler, int thinkLevel) throws Exception {

        AppSettings s = new AppSettings();
        s.mode = "openai";
        s.baseUrl = isBlank(baseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : baseUrl.trim();
        s.model = isBlank(model) ? "deepseek-v4-flash-0731" : model.trim();
        s.apiKey = isBlank(apiKey) ? "" : apiKey.trim();
        s.chatBaseUrl = s.baseUrl;
        s.chatModel = s.model;
        s.chatApiKey = s.apiKey;
        s.thinkLevel = thinkLevel;
        s.maxTokens = "110000";   // 输出默认 11 万（用户 2026-10-18 定）
        s.temperature = "0.6";
        s.connectTimeout = 60000;
        s.readTimeout = 300000;
        return AiChatStream.run(s, systemPrompt, history, userText,
                tools, handler, Math.max(2, maxIterations), null, null, null);
    }

    static String simpleChat(String baseUrl, String apiKey, String bodyJson) throws Exception {
        String base = isBlank(baseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : baseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(120000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + (isBlank(apiKey) ? "" : apiKey.trim()));
            OutputStream out = conn.getOutputStream();
            out.write(bodyJson.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.close();
            int code = conn.getResponseCode();
            String text = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            if (code >= 400) {
                throw new RuntimeException("HTTP " + code + " " + safeSnippet(text));
            }
            JSONObject root = new JSONObject(text);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                return null;
            }
            JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
            return msg == null ? null : safeOptString(msg, "content");
        } finally {
            conn.disconnect();
        }
    }
}