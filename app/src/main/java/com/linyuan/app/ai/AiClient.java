package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.MarkerStripper;
import com.linyuan.app.core.TextBudget;
import com.linyuan.app.perception.MemoryDim;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.data.MemoryExtractor;
import com.linyuan.app.data.AppDatabase;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AiClient {

    public static class ChatResult {
        public String content;
        public String reasoning;
        public String toolLog;
        public int promptTokens;
        public int completionTokens;
        public int totalTokens;
        /** 最后一次请求的 prompt 占用（模型自报，含 system + 工具 + 历史 + 本条消息）。
         *  看"离上下文上限还有多少"用它；promptTokens 是工具多轮累加，会把同一上下文重复计入。 */
        public int contextTokens;
        public String finishReason = "";
        public boolean truncated;
        public int continueRounds;
        public ChatResult(String content, String reasoning) {
            this.content = content;
            this.reasoning = reasoning;
            this.toolLog = "";
        }
    }

    /**
     * 进行中的工具调用记录。
     *
     * 为什么要有它：toolLog 是各 chatWithTools* 方法的局部变量，
     * 只有正常跑完才赋给 ChatResult；中途请求断开/抛异常时它随栈消失，
     * 调用方完全不知道"已经做过哪些操作" —— 用户那边看到的就是一片白干。
     * 这里在每次工具调用完成后同步写一份，失败时外部仍能取到。
     *
     * 只用于"把已完成的动作记进历史"，不做提示词注入 ——
     * 明确不告诉模型"你被打断了，请继续"：那样用户换了话题它还会回去做旧任务。
     */
    private static volatile String sLiveToolLog = "";

    /** 取本次请求已完成的工具调用记录（可能为空）。*/
    public static String takeLiveToolLog() {
        return sLiveToolLog == null ? "" : sLiveToolLog;
    }

    /** 开始一次新请求时清空，避免带入上一次的记录。*/
    public static void resetLiveToolLog() {
        sLiveToolLog = "";
    }

    static String toolSource(String name) {
        if ("web_search".equals(name)) return AiWebSearch.LAST_SEARCH_SOURCE == null ? "" : AiWebSearch.LAST_SEARCH_SOURCE;
        if ("fetch_url".equals(name)) return AiWebFetch.LAST_FETCH_SOURCE == null ? "" : AiWebFetch.LAST_FETCH_SOURCE;
        return "";
    }

    public static final String MARK_WEBSEARCH = ToolLogLine.MARK_WEBSEARCH;
    public static final String MARK_FALLBACK = ToolLogLine.MARK_FALLBACK;

    private static String appendToolLog(String existing, String name, String argSummary, String resultSummary) {
        return appendToolLog(existing, name, argSummary, resultSummary, "");
    }

    private static String appendToolLog(String existing, String name, String argSummary, String resultSummary, String source) {
        return appendToolLog(existing, name, argSummary, resultSummary, source, null);
    }

    private static String appendToolLog(String existing, String name, String argSummary,
                                        String resultSummary, String source, String resultDetail) {
        return ToolLogLine.append(existing, name, argSummary, resultSummary, source,
                resultDetail, TOOLS_DETAIL_CAP);
    }

    public static boolean isFallbackLine(String line) {
        return line != null && line.trim().startsWith("[FB]");
    }

    public static int countToolCalls(String toolLog, String toolName) {
        return com.linyuan.app.core.ToolCallSummary.count(toolLog, toolName);
    }

    private static int connTimeoutMs(AppSettings s, int def) {
        int v = s == null ? 0 : s.connectTimeout;
        return v > 0 ? v : def;
    }

    private static int readTimeoutMs(AppSettings s, int def) {
        int v = s == null ? 0 : s.readTimeout;
        return v > 0 ? v : def;
    }

    public static ChatResult chat(AppSettings settings, String userText,
                              List<String> memories, List<AppDatabase.MessageItem> history) throws Exception {
        return chat(settings, userText, memories, history, null);
    }

    public static ChatResult chat(AppSettings settings, String userText,
                              List<String> memories, List<AppDatabase.MessageItem> history,
                              String imageBase64Png) throws Exception {
        if (settings == null || "mock".equals(settings.mode) || isBlank(chatKey(settings))) {
            return new ChatResult(MemoryExtractor.mockReply(userText, memories), "");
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

        return postChatHttp(settings, endpoint, body);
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

    /** 发请求并解析本轮结果：4xx 抛 RuntimeException，缺 choices / message / 空正文都算失败。 */
    private static ChatResult postChatHttp(AppSettings settings, String endpoint, JSONObject body)
            throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(connection);
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings != null ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings != null ? settings.readTimeout : 120000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + chatKey(settings).trim());

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream output = connection.getOutputStream();
            output.write(payload);
            output.flush();
            output.close();

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = readAll(input);
            if (code >= 400) {
                throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(responseText)));
            }
            JSONObject root = new JSONObject(responseText);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new RuntimeException(AiResponseErrors.missingChoices());
            }
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) {
                throw new RuntimeException(AiResponseErrors.missingMessage());
            }
            String content = safeOptString(message, "content").trim();
            String reasoning = safeOptString(message, "reasoning_content").trim();
            if (reasoning.isEmpty()) {
                reasoning = safeOptString(message, "reasoning").trim();
            }
            if (content.isEmpty()) {
                throw new RuntimeException(AiResponseErrors.emptyReply());
            }
            return new ChatResult(content, reasoning);
        } finally {
            clearActiveConn(connection);
            connection.disconnect();
        }
    }

    public static String transcribeWav(AppSettings settings, File wavFile) throws Exception {
        return VoiceGateway.transcribeWav(settings, wavFile);
    }

    public static String synthesize(AppSettings settings, String text, File outputFile) throws Exception {
        return VoiceGateway.synthesize(settings, text, outputFile);
    }

    private static String pick(String value, String fallback) {
        return isBlank(value) ? fallback : value;
    }

    private static final ThreadLocal<Object> GEN_TOKEN = new ThreadLocal<>();

    public static void bindGenerationToken(Object token) {
        if (token == null) GEN_TOKEN.remove();
        else GEN_TOKEN.set(token);
    }

    public static void clearGenerationToken() {
        GEN_TOKEN.remove();
    }

    private static final java.util.Map<Object, java.util.Set<HttpURLConnection>> ACTIVE_CONNS =
            java.util.Collections.synchronizedMap(
                    new java.util.IdentityHashMap<Object, java.util.Set<HttpURLConnection>>());

    public static void registerActiveConn(HttpURLConnection conn) {
        registerActiveConn(GEN_TOKEN.get(), conn);
    }

    public static void registerActiveConn(Object token, HttpURLConnection conn) {
        if (token == null || conn == null) return;
        synchronized (ACTIVE_CONNS) {
            java.util.Set<HttpURLConnection> set = ACTIVE_CONNS.get(token);
            if (set == null) {
                set = java.util.Collections.newSetFromMap(
                        new java.util.IdentityHashMap<HttpURLConnection, Boolean>());
                ACTIVE_CONNS.put(token, set);
            }
            set.add(conn);
        }
    }

    public static void clearActiveConn(HttpURLConnection conn) {
        clearActiveConn(GEN_TOKEN.get(), conn);
    }

    public static void clearActiveConn(Object token, HttpURLConnection conn) {
        if (token == null || conn == null) return;
        synchronized (ACTIVE_CONNS) {
            java.util.Set<HttpURLConnection> set = ACTIVE_CONNS.get(token);
            if (set != null) {
                set.remove(conn);
                if (set.isEmpty()) ACTIVE_CONNS.remove(token);
            }
        }
    }

    public static void abortGeneration(Object token) {
        if (token == null) return;
        java.util.Set<HttpURLConnection> set;
        synchronized (ACTIVE_CONNS) {
            set = ACTIVE_CONNS.remove(token);
        }
        if (set == null) return;
        for (HttpURLConnection conn : set) {
            try { conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    public static boolean isAborted(Object token) {
        return token instanceof java.util.concurrent.atomic.AtomicBoolean
                && ((java.util.concurrent.atomic.AtomicBoolean) token).get();
    }

    public static String maskKey(String k) {
        if (k == null || k.isEmpty()) return com.linyuan.app.core.SecretMaskText.empty();
        if (k.length() <= 10) return k.charAt(0) + "***";
        return k.substring(0, 6) + "…" + k.substring(k.length() - 4);
    }

    public static void refreshSearchPool(AppSettings settings) {
        AiWebSearch.refreshSearchPool(settings);
    }

    public static int searchPoolSize() { return AiWebSearch.searchPoolSize(); }

    public static int poolReadyCount() { return AiWebSearch.poolReadyCount(); }

    public static <T> T withSearchLimit(java.util.function.Supplier<T> task,
                                        java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        return AiWebSearch.withSearchLimit(task, stopFlag);
    }

    public static JSONArray searchWebPublic(AppSettings settings, String query) throws Exception {
        return AiWebSearch.searchWebPublic(settings, query);
    }

    public static JSONArray searchWebPublic(AppSettings settings, String query, String freshness) throws Exception {
        return AiWebSearch.searchWebPublic(settings, query, freshness);
    }

    private static String between(String text, String open, String close) {
        return RssFeed.between(text, open, close);
    }

    static String stripXmlTags(String text) {
        return RssFeed.stripTags(text);
    }

    public static String fetchUrlText(AppSettings settings, String url) throws Exception {
        return AiWebFetch.fetchUrlText(settings, url);
    }

    public static String fetchUrlText(AppSettings settings, String url, int offset, int maxChars) throws Exception {
        return AiWebFetch.fetchUrlText(settings, url, offset, maxChars);
    }

    public static final int TOOLS_DETAIL_CAP = 120000;

    public static final int TOOLS_DETAIL_TOKEN_CAP = 150000;

    static String chatBase(AppSettings s) { return pick(s.chatBaseUrl, s.baseUrl); }
    static String chatKey(AppSettings s) { return pick(s.chatApiKey, s.apiKey); }
    static String chatModel(AppSettings s) { return pick(s.chatModel, s.model); }

    static int thinkingLevelOf(AppSettings s) {
        if (s == null) return ReasoningNegotiator.LEVEL_OFF;
        if (s.thinkLevel >= 0) return ReasoningNegotiator.clampLevel(s.thinkLevel);
        if (!s.enableThinking) return ReasoningNegotiator.LEVEL_OFF;
        return s.enableDeepThinking ? ReasoningNegotiator.LEVEL_HIGH : ReasoningNegotiator.LEVEL_MEDIUM;
    }

    static void probeReasoningAsync(String baseUrl, String apiKey, String model, int level) {
        probeReasoningAsync(baseUrl, apiKey, model, level, false);
    }

    static void probeReasoningAsync(String baseUrl, String apiKey, String model, int level,
                                    boolean suspectCachedStyle) {
        try {
            ReasoningNegotiator.probeReasoningAsync(baseUrl, apiKey, model, level, suspectCachedStyle);
        } catch (Exception ignored) { }
    }

    static String endpointFor(String base, String suffix) {

        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        if (b.endsWith("/v1") || b.endsWith("/compatible-mode/v1")) {
            return b + suffix;
        }
        return b + "/v1" + suffix;
    }

    public static ChatResult chatDirect(String baseUrl, String apiKey, String model,
                                        String systemPrompt, List<AppDatabase.MessageItem> history,
                                        String userText, JSONArray tools, int maxIterations) throws Exception {
        return chatDirect(baseUrl, apiKey, model, systemPrompt, history, userText, tools, maxIterations, null);
    }

    public static ChatResult chatDirect(String baseUrl, String apiKey, String model,
                                        String systemPrompt, List<AppDatabase.MessageItem> history,
                                        String userText, JSONArray tools, int maxIterations,
                                        ToolHandler handler) throws Exception {
        return chatDirect(baseUrl, apiKey, model, systemPrompt, history, userText,
                tools, maxIterations, handler, -1);
    }

    public static ChatResult chatDirect(String baseUrl, String apiKey, String model,
                                        String systemPrompt, List<AppDatabase.MessageItem> history,
                                        String userText, JSONArray tools, int maxIterations,
                                        ToolHandler handler, int thinkLevel) throws Exception {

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
        return chatWithToolsStream(s, systemPrompt, history, userText,
                tools, handler, Math.max(2, maxIterations), null);
    }

    public static String simpleChat(String baseUrl, String apiKey, String bodyJson) throws Exception {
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
            out.flush(); out.close();
            int code = conn.getResponseCode();
            String text = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            if (code >= 400) throw new RuntimeException("HTTP " + code + " " + safeSnippet(text));
            JSONObject root = new JSONObject(text);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) return null;
            JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
            return msg == null ? null : safeOptString(msg, "content");
        } finally {
            conn.disconnect();
        }
    }

    public static String defaultBaseUrl(String mode) {
        if ("dashscope".equals(mode)) {
            return "https://dashscope.aliyuncs.com/compatible-mode/v1";
        }
        if ("ark".equals(mode)) {
            return "https://ark.cn-beijing.volces.com/api/v3";
        }
        if ("openai".equals(mode)) {
            return "https://api.openai.com/v1";
        }
        return "";
    }

    static String readAll(InputStream input) throws Exception {
        if (input == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append("\n");
            }
        }
        return builder.toString();
    }

    static String safeSnippet(String text) {
        if (text == null) return "";
        return text.length() > 180 ? text.substring(0, 180) : text;
    }

    static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    static String safeOptString(JSONObject obj, String key) {
        if (obj == null || obj.isNull(key)) return "";
        Object v = obj.opt(key);
        if (v == null || v == JSONObject.NULL) return "";
        return v instanceof String ? (String) v : String.valueOf(v);
    }

    static String toolErrorJson(String message) {
        try {
            return new JSONObject().put("error", message == null ? ToolErrorText.unknown() : message).toString();
        } catch (Exception e) {
            return ToolErrorText.executionFailedJson();
        }
    }

    static final String ARGS_BROKEN_KEY = "__args_parse_error__";

    private static JSONObject parseToolArgs(String argStr) {
        String s = argStr == null ? "" : argStr.trim();
        if (s.isEmpty()) return new JSONObject();
        try {
            return new JSONObject(s);
        } catch (Exception e) {
            JSONObject o = new JSONObject();
            try { o.put(ARGS_BROKEN_KEY, s); } catch (Exception ignored) { }
            return o;
        }
    }

    static String argsBrokenJson(JSONObject args) {
        String raw = args == null ? "" : args.optString(ARGS_BROKEN_KEY, "");
        if (raw.length() > 500) raw = raw.substring(0, 500) + ToolErrorText.truncatedSuffix();
        try {
            return new JSONObject().put("error",
                    ToolErrorText.badJsonExplanation(raw)).toString();
        } catch (Exception e) {
            return ToolErrorText.badJsonJson();
        }
    }

    private static String callTool(ToolHandler handler, String name, JSONObject args) {
        if (args != null && args.has(ARGS_BROKEN_KEY)) return argsBrokenJson(args);
        try {
            return handler.handle(name, args);
        } catch (Exception e) {
            return toolErrorJson(e.getMessage());
        }
    }

    public static String stripMarkersPublic(String content) {
        return stripMarkers(content);
    }

    public static String stripFinalMarkers(String c) {
        return MarkerStripper.stripFinalMarkers(c);
    }

    public static String stripMarkersPublicKeepSections(String content) {
        return MarkerStripper.stripKeepSections(content);
    }

    private static void appendHistoryMessage(JSONArray messages, AppDatabase.MessageItem item) throws Exception {
        String[] parts = splitSpeechAndTools(item.content);
        String speech = parts[0], tools = parts[1];

        if (!speech.isEmpty() && ReplyGuard.findFabricatedToolLine(speech) != null) {
            speech = ReplyGuard.stripFabricatedToolLines(speech);
        }
        if (!speech.isEmpty()) {
            messages.put(new JSONObject()
                    .put("role", "user".equals(item.role) ? "user" : "assistant")
                    .put("content", speech));
        }
        if (!tools.isEmpty()) {
            messages.put(new JSONObject().put("role", "user")
                    .put("content", buildToolRecordMessage(tools)));
        }
    }

    /** 估算"真正会发送的历史"token：与请求走同一条转换路径（发言/工具记录拆分 + 工具回放包装）。
     *  上下文用量弹窗用它，避免"全部消息"与"实发子集"两个口径对不上。 */
    public static int estimateSentHistoryTokens(List<AppDatabase.MessageItem> history) {
        if (history == null || history.isEmpty()) return 0;
        JSONArray arr = new JSONArray();
        try {
            for (AppDatabase.MessageItem item : history) appendHistoryMessage(arr, item);
        } catch (Exception e) {
            return 0;
        }
        return estimateTokensText(arr.toString());
    }

    public static String[] splitSpeechAndTools(String content) {
        return SpeechToolSplitter.split(content);
    }

    private static String buildToolRecordMessage(String tools) {
        return "[System log · past tool calls] Below are the web/browser actions you **actually performed** earlier, "
                + "as logged by the system (this is the system's own bookkeeping, not something you wrote; it exists so you don't repeat actions):\n"
                + tools + "\n"
                + "⚠️ Note: these are **system logs**. Whenever you need to act now, "
                + "**you must issue a real tool call** — never write out log lines like these as a substitute for actually performing the action.";
    }

    private static String stripMarkers(String content) {
        return MarkerStripper.stripAll(content);
    }

    private static String stripThinkingTags(String text) {
        return MarkerStripper.stripThinkingTags(text);
    }

    public static boolean hasThinkingTags(String text) {
        return MarkerStripper.hasThinkingTags(text);
    }
    private static String stripNativeToolSyntax(String text) {
        return MarkerStripper.stripNativeToolSyntax(text);
    }

    private static JSONObject multimodalUserMessage(String userText, String imageBase64Png) throws Exception {
        JSONObject msg = new JSONObject();
        msg.put("role", "user");
        if (imageBase64Png == null || imageBase64Png.trim().isEmpty()) {
            msg.put("content", userText == null ? "" : userText);
            return msg;
        }
        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("type", "text")
                .put("text", userText == null ? "" : userText));
        parts.put(new JSONObject().put("type", "image_url")
                .put("image_url", new JSONObject()
                        .put("url", "data:image/png;base64," + imageBase64Png.trim())));
        msg.put("content", parts);
        return msg;
    }

    public static final String KEY_VISION_IMAGE = "vision_image_path";

    public static String fileToBase64Jpeg(String path, int maxSide, int quality) {
        return AiVisionClient.fileToBase64Jpeg(path, maxSide, quality);
    }

    public static String describeImage(AppSettings settings, String base64Png, String userPrompt) throws Exception {
        return AiVisionClient.describeImage(settings, base64Png, userPrompt);
    }

    public static void injectToolImageIfAny(AppSettings settings, JSONArray messages, String toolResult) {

        if (toolResult == null || toolResult.isEmpty()) return;
        if (messages == null) return;
        String path = toolImagePathFromResult(toolResult);
        if (path == null || path.trim().isEmpty()) return;
        final String p = path.trim();
        android.util.Log.i("VC_IMG", ImageLogText.found(p));

        String b64 = fileToBase64Jpeg(p, 1024, 80);
        if (b64 == null) {
            android.util.Log.w("VC_IMG", ImageLogText.readFailed(p));
            appendUserNote(messages, "(The screenshot was saved to " + p + ", but reading the image data failed — you cannot see the screen.)");
            return;
        }

        if (settings != null && settings.visionUseMainModel && attachImageToMainModel(messages, b64)) return;

        describeImageForTool(messages, settings, b64, p);
    }

    private static String toolImagePathFromResult(String toolResult) {
        try {
            JSONObject o = new JSONObject(toolResult);
            return o.optString(KEY_VISION_IMAGE, "");
        } catch (Throwable t) {
            android.util.Log.w("VC_IMG", ImageLogText.toolResultNotJson(t.getMessage()));
            return null;
        }
    }

    private static void appendUserNote(JSONArray messages, String content) {
        try {
            messages.put(new JSONObject().put("role", "user").put("content", content));
        } catch (Throwable ignored) { }
    }

    private static boolean attachImageToMainModel(JSONArray messages, String b64) {
        try {
            messages.put(multimodalUserMessage(
                    "This is a screenshot just taken of the phone screen (a real capture). Base your answer/judgment on what you actually see; "
                            + "do not describe the screen contents from guesswork.", b64));
            android.util.Log.i("VC_IMG", ImageLogText.attachedToMain(b64.length()));
            return true;
        } catch (Throwable t) {
            android.util.Log.w("VC_IMG", ImageLogText.mainAttachFailed(t));
            return false;
        }
    }

    private static void describeImageForTool(JSONArray messages, AppSettings settings, String b64, String p) {
        try {
            String desc = describeImage(settings, b64,
                    "This is a screenshot of a phone screen. Describe its contents in detail: what screen this is, what text appears, "
                            + "whether there are images and what they depict, and where the tappable buttons and input fields are. Answer in Chinese.");
            messages.put(new JSONObject().put("role", "user").put("content",
                    "(You cannot see the image; below is a vision model's description of this screen screenshot. Answer based on it, "
                            + "and do not invent anything the description does not contain:)\n" + (desc == null ? "(description failed)" : desc)));
            android.util.Log.i("VC_IMG", ImageLogText.auxDescribed(desc == null ? 0 : desc.length()));
        } catch (Throwable t) {
            android.util.Log.w("VC_IMG", ImageLogText.auxFailed(t));
            appendUserNote(messages, "(The screenshot was saved to " + p + ", but the vision model failed to describe it: " + t.getMessage() + ")");
        }
    }

    public static boolean hasNativeToolSyntax(String text) {
        if (text == null) return false;
        return text.contains("DSML") || text.contains("<tool_call");
    }

    public interface ToolHandler {
        String handle(String name, JSONObject arguments) throws Exception;
    }

    public interface StreamListener {
        void onReasoningDelta(String delta);
        void onContentDelta(String delta);
        void onToolStart(String name, String argSummary);
        void onToolEnd(String name, String resultSummary);

        default void onRoundDiscarded(String reason) { }

        default void onContinue(String note) { }
    }

    public static class ToolsUnsupportedException extends Exception {
        public ToolsUnsupportedException(String message) { super(message); }
    }

    public static ChatResult chatWithToolsStream(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations, StreamListener listener) throws Exception {
        return chatWithToolsStream(settings, systemPrompt, history, userText,
                tools, handler, maxIterations, listener,
                (java.util.concurrent.atomic.AtomicBoolean) null, (String) null);
    }

    public static ChatResult chatWithToolsStream(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations, StreamListener listener,
            String imageBase64Png) throws Exception {
        return chatWithToolsStream(settings, systemPrompt, history, userText,
                tools, handler, maxIterations, listener,
                (java.util.concurrent.atomic.AtomicBoolean) null, imageBase64Png);
    }

    public static ChatResult chatWithToolsStream(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations, StreamListener listener,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        return chatWithToolsStream(settings, systemPrompt, history, userText, tools, handler,
                maxIterations, listener, stopFlag, (String) null);
    }

    public static ChatResult chatWithToolsStream(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations, StreamListener listener,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag, String imageBase64Png) throws Exception {
        String base = chatBase(settings);
        String endpoint = endpointFor(base, "/chat/completions");

        JSONArray messages = buildChatMessages(systemPrompt, history, userText, imageBase64Png);

        int iterations = Math.max(2, maxIterations);

        final int maxContinues = 3;
        final int[] continueRounds = {0};
        final StringBuilder carry = new StringBuilder();
        final boolean[] completeConfirmed = {false};

        StringBuilder reasoningAll = new StringBuilder();

        StringBuilder contentAll = new StringBuilder();
        String lastReasoning = "";
        String toolLog = "";

        final int[] nudgedThisTurn = {0};

        ReasoningNegotiator.Style floatStyle = null;
        int floatAttempt = 0;

        int floatValueIndex = 0;

        int accPrompt = 0, accCompletion = 0;
        final int[] lastPromptTok = {0};
        boolean sawUsageAny = false;
        for (int iter = 0; iter < iterations; iter++) {

            if (stopFlag != null && stopFlag.get()) break;

            // 最后一轮不发工具（2026-10-17 修）：原来只要模型调了工具就 continue 再发工具，
            // 最后一轮也一样 —— 于是一路调工具、把预算烧光、一个字都没写（用户实测
            // "回报后主助手又跑了一轮：0 字"，240 字那次是恰好收尾写了）。
            // 撤掉最后一轮的工具，它就只剩"写正文"这一条路。
            // 轮数 <= 2 时不启用：那种调用本来就是"要么一次工具、要么直接写"，
            // 再收一轮就没工具可用了（下限 2 是函数开头 Math.max(2, ...) 定的）。
            boolean lastRound = iterations > 2 && iter == iterations - 1;
            boolean sendTools = tools != null && tools.length() > 0 && !lastRound;
            JSONObject body = buildChatStreamBody(settings, messages, tools, sendTools);

            ReasoningNegotiator.Applied floatApplied = applyChatReasoning(body, settings, floatAttempt);
            floatStyle = floatApplied == null ? null : floatApplied.style;
            floatValueIndex = floatApplied == null ? 0 : floatApplied.valueIndex;

            StreamTurn turn = streamTurn(settings, endpoint, body, listener, stopFlag, iter, sendTools);
            if (turn.stopped) {
                appendStoppedContent(contentAll, turn);
                android.util.Log.i("VC_STREAM", StreamDiagText.pausedKept(turn.content.length()));
                break;
            }
            StringBuilder contentBuf = new StringBuilder(turn.content);
            StringBuilder reasoningBuf = new StringBuilder(turn.reasoning);
            ToolCallAssembler toolAcc = turn.tools;
            final String[] finishReason = {turn.finishReason};
            final boolean[] sawDone = {turn.sawDone};
            final boolean[] sawFinish = {turn.sawFinish};
            int reqPrompt = turn.prompt, reqCompletion = turn.completion;
            boolean sawUsage = turn.sawUsage;
            if (reqPrompt > 0) lastPromptTok[0] = reqPrompt;

            accPrompt += reqPrompt;
            accCompletion += reqCompletion;
            if (sawUsage) sawUsageAny = true;

            String reasoning = reasoningBuf.toString().trim();

            ReasoningNegotiator.Applied retryStyle = retryReasoningStyle(settings, body, contentBuf,
                    reasoning, floatAttempt);
            if (retryStyle != null) {
                floatStyle = retryStyle.style;
                floatValueIndex = retryStyle.valueIndex;
                floatAttempt++;

                continue;
            }
            probeMissingReasoning(settings, contentBuf, reasoning);
            lastReasoning = appendStreamReasoning(reasoningAll, reasoning, lastReasoning,
                    floatStyle, floatValueIndex, settings, listener);

            if (sendTools && handler != null && !toolAcc.isEmpty()) {
                toolLog = runToolRound(settings, messages, toolAcc, contentBuf, contentAll,
                        handler, listener, stopFlag, toolLog);
                continue;
            }

            String content = contentBuf.toString().trim();

            content = mergeCarriedContent(carry, contentBuf, completeConfirmed, content);

            // 上游说"我说完了"（DONE/finish_reason），不代表内容真的说完了 ——
            // 实测遇到过正文停在「…还是你有」这种半句话上，上游却正常收尾。
            // 所以"内容看起来没写完"要单独成一条判据，不受流状态影响（见 ReplyCut）。
            boolean roundCut = ReplyCut.roundCut(content, completeConfirmed[0],
                    stopFlag != null && stopFlag.get(), finishReason[0], sawDone[0], sawFinish[0]);

            boolean producedNew = contentBuf.length() > 0;
            if (startContinuation(content, roundCut, producedNew, continueRounds, maxContinues,
                    carry, messages, finishReason, sawDone, listener)) {
                continue;
            }

            if (nudgeReplyIfNeeded(content, toolLog, sendTools, handler != null, !toolAcc.isEmpty(),
                    nudgedThisTurn, contentAll, messages, listener)) {
                continue;
            }

            if (!content.isEmpty()) {
                String fullReasoning = resolveFullReasoning(reasoningAll, reasoning, lastReasoning);

                if ("length".equals(finishReason[0])) {
                    android.util.Log.w("VC_AGENT", StreamDiagText.maxTokensCut());
                }

                String full = sanitizeFullContent(contentAll, content, toolLog);
                return buildChatStreamResult(full, fullReasoning, toolLog, accPrompt, lastPromptTok,
                        accCompletion, finishReason, continueRounds, roundCut, maxContinues);
            }
            messages.put(new JSONObject().put("role", "user").put("content", "Give your final answer in Chinese."));
        }

        // 最后一道保险（2026-10-17 加）：整轮跑完还是没写正文，就撤掉工具、
        // 把已经查到的结果带上，再要一次结论。子智能体那条路早有同样的兜底
        //（"去掉工具，带着资料要一次结论"），主助手/唤醒轮一直缺这一个。
        applyNoContentFallback(settings, systemPrompt, userText, toolLog, contentAll, tools, handler, stopFlag);

        return buildChatStreamFallback(contentAll, reasoningAll, lastReasoning, toolLog, accPrompt,
                lastPromptTok, accCompletion, continueRounds);
    }

    /** 回复被截断：排一次续写；返回 true 表示本轮要继续。 */
    private static boolean startContinuation(String content, boolean roundCut, boolean producedNew,
            int[] continueRounds, int maxContinues, StringBuilder carry, JSONArray messages,
            String[] finishReason, boolean[] sawDone, StreamListener listener) throws Exception {
        if (!(roundCut && continueRounds[0] < maxContinues
                && (producedNew || continueRounds[0] == 0))) {
            return false;
        }
        continueRounds[0]++;
        android.util.Log.w("VC_STREAM", StreamDiagText.truncated(finishReason[0], sawDone[0],
                content.length(), continueRounds[0]));
        if (listener != null) {
            listener.onContinue(com.linyuan.app.core.StreamRunText.continueNotice(continueRounds[0]));
        }
        carry.append(content);
        addContinueMessages(messages, content);
        return true;
    }

    /** 空思考且无正文 → 换参数风格再试；返回下一次要用的风格，null 表示不重试。 */
    private static ReasoningNegotiator.Applied retryReasoningStyle(AppSettings settings, JSONObject body,
            StringBuilder contentBuf, String reasoning, int floatAttempt) throws Exception {
        if (contentBuf.length() == 0
                && ReasoningNegotiator.shouldRetry(thinkingLevelOf(settings), reasoning.length(),
                        floatAttempt, chatBase(settings), chatModel(settings))) {
            ReasoningNegotiator.Applied next =
                    ReasoningNegotiator.applyReasoning(body, chatBase(settings), chatModel(settings),
                            thinkingLevelOf(settings), floatAttempt + 1);
            if (next != null) {
                android.util.Log.i("VC_REASON",
                        StreamDiagText.reasoningRetry(next.style.id, floatAttempt + 2));
                return next;
            }
        }
        return null;
    }

    /** 本轮有正文却没有思考：不动界面内容，后台探测一次正确参数。 */
    private static void probeMissingReasoning(AppSettings settings, StringBuilder contentBuf, String reasoning) {
        if (contentBuf.length() > 0 && reasoning.isEmpty()
                && thinkingLevelOf(settings) >= ReasoningNegotiator.LEVEL_LOW) {

            android.util.Log.i("VC_REASON", StreamDiagText.reasoningProbe());
            probeReasoningAsync(chatBase(settings), chatKey(settings), chatModel(settings),
                    thinkingLevelOf(settings), true);
        }
    }

    /** 只说不做/该收敛等纠正：返回 true 表示本轮已作废并继续下一轮。 */
    private static boolean nudgeReplyIfNeeded(String content, String toolLog, boolean sendTools,
            boolean hasHandler, boolean toolsEmpty, int[] nudgedThisTurn, StringBuilder contentAll,
            JSONArray messages, StreamListener listener) throws Exception {
        ReplyNudge.Kind nudge = ReplyNudge.decide(content, toolLog, sendTools,
                hasHandler, toolsEmpty, nudgedThisTurn[0]);
        if (nudge == ReplyNudge.Kind.NONE) return false;
        nudgedThisTurn[0]++;
        String msg = ReplyNudge.logMessage(nudge, content, nudgedThisTurn[0]);
        if (ReplyNudge.logsAsWarning(nudge)) {
            android.util.Log.w("VC_AGENT", msg);
        } else {
            android.util.Log.i("VC_AGENT", msg);
        }
        String note = ReplyNudge.discardNote(nudge);
        if (note != null && listener != null) listener.onRoundDiscarded(note);
        addNudgeMessages(messages, nudge, content);
        if (ReplyNudge.countsTowardAnswer(nudge)) {
            if (contentAll.length() > 0) contentAll.append("\n\n");
            contentAll.append(content);
        }
        return true;
    }

    /** 整轮没写正文时：撤掉工具、带上已查到的结果再要一次结论。 */
    private static void applyNoContentFallback(AppSettings settings, String systemPrompt, String userText,
            String toolLog, StringBuilder contentAll, JSONArray tools, ToolHandler handler,
            java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        if (contentAll.toString().trim().isEmpty()
                && tools != null && tools.length() > 0 && handler != null
                && (stopFlag == null || !stopFlag.get())) {
            String forced = concludeWithoutTools(settings, systemPrompt, userText, toolLog);
            if (!forced.isEmpty()) contentAll.append(forced);
        }
    }

    /** 主助手这一轮的请求体：模型、采样参数、工具清单、流式选项。 */
    private static JSONObject buildChatStreamBody(AppSettings settings, JSONArray messages,
            JSONArray tools, boolean sendTools) throws Exception {
        JSONObject body = ChatBody.build(chatModel(settings), messages, true,
                settings.maxTokens, settings.temperature, settings.topP);
        if (sendTools) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }

        try {
            JSONObject streamOpts = new JSONObject();
            streamOpts.put("include_usage", true);
            body.put("stream_options", streamOpts);
        } catch (Exception ignored) { }
        return body;
    }

    /** 系统提示 + 历史 + 本轮输入（含图片）拼成 messages。 */
    private static JSONArray buildChatMessages(String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText, String imageBase64Png) throws Exception {
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        if (history != null) {
            for (AppDatabase.MessageItem item : history) {
                appendHistoryMessage(messages, item);
            }
        }
        messages.put(multimodalUserMessage(userText, imageBase64Png));
        return messages;
    }

    /** 思考档位协商：把 reasoning 参数写进 body，返回本次用上的风格。 */
    private static ReasoningNegotiator.Applied applyChatReasoning(JSONObject body,
            AppSettings settings, int floatAttempt) throws Exception {
        ReasoningNegotiator.Applied floatApplied = ReasoningNegotiator.applyReasoning(
                body, chatBase(settings), chatModel(settings), thinkingLevelOf(settings), floatAttempt);
        return floatApplied;
    }

    /** 用户暂停：已经生成的那段要留下。 */
    private static void appendStoppedContent(StringBuilder contentAll, StreamTurn turn) {
        if (turn.content.length() > 0) {
            if (contentAll.length() > 0) contentAll.append("\n\n");
            contentAll.append(turn.content);
        }
    }

    /** 本轮思考：累计进 reasoningAll，并回传最新的 lastReasoning。 */
    private static String appendStreamReasoning(StringBuilder reasoningAll, String reasoning,
            String lastReasoning, ReasoningNegotiator.Style floatStyle, int floatValueIndex,
            AppSettings settings, StreamListener listener) {
        if (!reasoning.isEmpty()) {
            lastReasoning = reasoning;

            if (floatStyle != null) {
                ReasoningNegotiator.rememberSuccess(chatBase(settings), chatModel(settings),
                        floatStyle, floatValueIndex);
            }

            if (reasoningAll.length() > 0) reasoningAll.append("\n\n");
            reasoningAll.append(reasoning);

            if (listener != null) listener.onReasoningDelta("\n\n");
        }
        return lastReasoning;
    }

    /** 续写：上一段被上游掐断时，把它拼回本段开头。 */
    private static String mergeCarriedContent(StringBuilder carry, StringBuilder contentBuf,
            boolean[] completeConfirmed, String content) {
        if (carry.length() > 0) {
            String held = carry.toString();
            carry.setLength(0);
            if (content.isEmpty() || ReplyGuard.isContinueDone(content)) {
                content = held;
            } else {
                content = held + ReplyGuard.stripContinueMarkers(ReplyGuard.stripOverlapPrefix(held, content));
            }
            if (ReplyGuard.isContinueDone(contentBuf.toString())) completeConfirmed[0] = true;
        }
        return content;
    }

    /** 续写回灌：把上一段和「接着写」的追问塞回 messages。 */
    private static void addContinueMessages(JSONArray messages, String content) throws Exception {
        messages.put(new JSONObject().put("role", "assistant").put("content", content));
        messages.put(new JSONObject().put("role", "user").put("content",
                "Your previous reply broke off at “" + ReplyGuard.tailForPrompt(content) + "” — that was not you finishing; "
                        + "the upstream/network cut this output short.\n"
                        + "If that passage was in fact already a complete reply, **reply with just the single token " + ReplyGuard.CONTINUE_DONE
                        + "** and nothing else.\n"
                        + "Otherwise keep writing from exactly where it broke off: do not repeat what you already wrote, do not start over, "
                        + "do not explain or apologize — just pick up mid-sentence with the very next words."));
    }

    /** 纠正回灌：这一轮被判「只说不做」时，把纠正语塞回 messages。 */
    private static void addNudgeMessages(JSONArray messages, ReplyNudge.Kind nudge, String content) throws Exception {
        messages.put(new JSONObject().put("role", "assistant")
                .put("content", ReplyNudge.assistantContent(nudge, content)));
        messages.put(new JSONObject().put("role", "user")
                .put("content", ReplyNudge.followUpPrompt(nudge, content)));
    }

    /** 最终答复里的思考：优先用累计的思考，没有就用本轮的。 */
    private static String resolveFullReasoning(StringBuilder reasoningAll, String reasoning,
            String lastReasoning) {
        String fullReasoning = reasoningAll.length() > 0 ? reasoningAll.toString()
                : (reasoning.isEmpty() ? lastReasoning : reasoning);
        return fullReasoning;
    }

    /** 最终答复正文：接上之前的内容，并清掉伪造的工具记录行。 */
    private static String sanitizeFullContent(StringBuilder contentAll, String content, String toolLog) {
        String full = content;
        if (contentAll.length() > 0) full = contentAll + "\n\n" + content;

        if (toolLog == null || toolLog.trim().isEmpty()) {
            if (ReplyGuard.findFabricatedToolLine(full) != null) {
                android.util.Log.w("VC_AGENT", UpstreamCompatText.forgedLinesCleared());
                full = ReplyGuard.stripFabricatedToolLines(full);
            }
        }
        return full;
    }

    /** 本轮拿到正文：拼成最终结果。 */
    private static ChatResult buildChatStreamResult(String full, String fullReasoning, String toolLog,
            int accPrompt, int[] lastPromptTok, int accCompletion, String[] finishReason,
            int[] continueRounds, boolean roundCut, int maxContinues) {
        ChatResult r = new ChatResult(full, fullReasoning);
        r.toolLog = toolLog;
        r.promptTokens = accPrompt;
        r.contextTokens = lastPromptTok[0];
        r.completionTokens = accCompletion;
        r.totalTokens = accPrompt + accCompletion;
        r.finishReason = finishReason[0];
        r.continueRounds = continueRounds[0];
        r.truncated = roundCut && continueRounds[0] >= maxContinues;
        return r;
    }

    /** 轮数用尽也没正文时的兜底结果。 */
    private static ChatResult buildChatStreamFallback(StringBuilder contentAll, StringBuilder reasoningAll,
            String lastReasoning, String toolLog, int accPrompt, int[] lastPromptTok,
            int accCompletion, int[] continueRounds) {
        ChatResult fallback = new ChatResult(contentAll.toString().trim(),
                reasoningAll.length() > 0 ? reasoningAll.toString() : lastReasoning);
        fallback.toolLog = toolLog;
        fallback.promptTokens = accPrompt;
        fallback.contextTokens = lastPromptTok[0];
        fallback.completionTokens = accCompletion;
        fallback.totalTokens = accPrompt + accCompletion;
        fallback.continueRounds = continueRounds[0];
        return fallback;
    }

    /** 一轮流式请求的全部产物；HTTP 建连、SSE 解析、用量统计都收在这里。 */
    private static final class StreamTurn {
        String content = "";
        String reasoning = "";
        ToolCallAssembler tools = new ToolCallAssembler();
        String finishReason = "";
        boolean sawDone;
        boolean sawFinish;
        boolean sawUsage;
        boolean stopped;
        int prompt;
        int completion;
    }

    /** 执行本轮 tool_calls：回灌 assistant/tool 消息、跑工具、记日志；返回更新后的 toolLog。 */
    private static String runToolRound(AppSettings settings, JSONArray messages, ToolCallAssembler toolAcc,
            StringBuilder contentBuf, StringBuilder contentAll, ToolHandler handler,
            StreamListener listener, java.util.concurrent.atomic.AtomicBoolean stopFlag,
            String toolLog) throws Exception {
        JSONObject assistantMsg = toolAcc.toAssistantMessage(contentBuf.toString());
        messages.put(assistantMsg);
        JSONArray toolCalls = assistantMsg.optJSONArray("tool_calls");

        if (contentBuf.length() > 0) {
            String roundText = contentBuf.toString().trim();
            if (!roundText.isEmpty()) {
                if (contentAll.length() > 0) contentAll.append("\n\n");
                contentAll.append(roundText);
            }
        }
        for (int i = 0; i < toolCalls.length(); i++) {

            if (stopFlag != null && stopFlag.get()) break;
            JSONObject call = toolCalls.getJSONObject(i);
            String id = call.optString("id", "call_" + i);
            JSONObject fn = call.optJSONObject("function");
            String name = fn == null ? "" : fn.optString("name", "");
            String argStr = fn == null ? "{}" : fn.optString("arguments", "{}");
            JSONObject args = parseToolArgs(argStr);

            if (listener != null) listener.onToolStart(name, ToolSummary.argSummary(name, args));
            String result = callTool(handler, name, args);

            if (listener != null) listener.onToolEnd(name, ToolSummary.resultSummary(name, result));
            toolLog = appendToolLog(toolLog, name, ToolSummary.argSummary(name, args), ToolSummary.resultSummary(name, result),
                    toolSource(name), ToolSummary.webDetail(name, result, TOOLS_DETAIL_CAP));
            // 同步一份到静态区：请求中途断了也能知道做过什么
            sLiveToolLog = toolLog;
            JSONObject toolMsg = new JSONObject();
            toolMsg.put("role", "tool");
            toolMsg.put("tool_call_id", id);
            toolMsg.put("content", result == null ? "" : result);
            messages.put(toolMsg);

            injectToolImageIfAny(settings, messages, result);
        }
        return toolLog;
    }

    /** 轮数用光仍无正文：撤掉工具、把已查到的资料带上再要一次结论；失败返回空串。 */
    private static String concludeWithoutTools(AppSettings settings, String systemPrompt,
            String userText, String toolLog) {
        try {
            String digest = toolLog == null ? "" : toolLog.trim();
            android.util.Log.w("VC_AGENT", UpstreamCompatText.noContentFallback());
            String ask = "[Tool rounds are used up - write the conclusion now, call no tool]\n\n"
                    + "[Data already gathered]\n" + (digest.isEmpty() ? "(nothing)" : digest)
                    + "\n\n[Original request]\n" + (userText == null ? "" : userText);
            ChatResult forced = chatDirect(chatBase(settings), chatKey(settings), chatModel(settings),
                    systemPrompt, null, ask, null, 2, null, thinkingLevelOf(settings));
            if (forced != null && forced.content != null && !forced.content.trim().isEmpty()) {
                return forced.content.trim();
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_AGENT", UpstreamCompatText.retryWithoutToolsFailed(t.getMessage()));
        }
        return "";
    }

    private static void configureStreamPost(HttpURLConnection conn, AppSettings settings, JSONObject body)
            throws Exception {
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(connTimeoutMs(settings, 20000));
        conn.setReadTimeout(readTimeoutMs(settings, 120000));
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "text/event-stream");
        conn.setRequestProperty("Authorization", "Bearer " + chatKey(settings).trim());
        OutputStream output = conn.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    private static final class StreamUsage {
        int prompt;
        int completion;
        boolean sawUsage;
    }

    private static StreamTurn streamTurn(AppSettings settings, String endpoint, JSONObject body,
            StreamListener listener, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
            int iter, boolean sendTools) throws Exception {
        StreamTurn turn = new StreamTurn();
        StreamState st = new StreamState();
        final StringBuilder contentBuf = st.contentBuf;
        final StringBuilder reasoningBuf = st.reasoningBuf;
        final String[] finishReason = st.finishReason;
        final boolean[] sawDone = st.sawDone;
        final boolean[] sawFinish = st.sawFinish;
        final long sseStartAt = st.sseStartAt;
        final int[] cdCount = st.cdCount, cdMaxLen = st.cdMaxLen;
        final long[] cdFirstAt = st.cdFirstAt, cdLastAt = st.cdLastAt;
        final int[] rdCount = st.rdCount;
        StreamUsage usage = new StreamUsage();

        android.util.Log.i("VC_SDIAG", StreamDiagText.iterationStart(iter, body.optString("model"),
                body.opt("max_tokens"), sendTools));

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(stopFlag, connection);
        try {
            configureStreamPost(connection, settings, body);
            int code = connection.getResponseCode();
            if (code >= 400) {
                String err = readAll(connection.getErrorStream());
                connection = resolveStreamError(err, code, settings, endpoint, body, connection,
                        stopFlag, iter, sendTools);
            }

            usage = readStreamResponse(connection, st, turn.tools, listener, stopFlag);
        } catch (Exception e) {
            handleStreamFailure(e, stopFlag, turn, contentBuf);
        } finally {
            clearActiveConn(stopFlag, connection);
            connection.disconnect();
        }

        fillTurnFromState(turn, contentBuf, reasoningBuf, finishReason, sawDone, sawFinish, usage);

        if (!turn.stopped) {
            logStreamDiag(st, iter, contentBuf);
        }
        return turn;
    }

    /** 流中断的处理：用户主动停 → stopped；否则只有「已收到内容 + IO 异常」才算截断，其他照旧抛。 */
    private static void handleStreamFailure(Exception e, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                            StreamTurn turn, StringBuilder contentBuf) throws Exception {
        if (stopFlag != null && stopFlag.get()) {
            turn.stopped = true;
        } else {
            boolean stalledMidStream = contentBuf.length() > 0
                    && (e instanceof java.io.IOException);
            if (!stalledMidStream) throw e;
            android.util.Log.w("VC_STREAM", StreamDiagText.streamBroke(e.getClass().getSimpleName(),
                    safeSnippet(String.valueOf(e.getMessage())), contentBuf.length()));
        }
    }

    /** 把流式状态照抄进返回值（含中断/截断时已经收到的部分）。 */
    private static void fillTurnFromState(StreamTurn turn, StringBuilder contentBuf, StringBuilder reasoningBuf,
                                          String[] finishReason, boolean[] sawDone, boolean[] sawFinish,
                                          StreamUsage usage) {
        turn.content = contentBuf.toString();
        turn.reasoning = reasoningBuf.toString();
        turn.finishReason = finishReason[0];
        turn.sawDone = sawDone[0];
        turn.sawFinish = sawFinish[0];
        turn.sawUsage = usage.sawUsage;
        turn.prompt = usage.prompt;
        turn.completion = usage.completion;
    }

    private static StreamUsage readStreamResponse(HttpURLConnection connection, StreamState st,
            ToolCallAssembler tools, StreamListener listener,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        StreamUsage usage = new StreamUsage();
        pumpStreamChunks(reader, st, tools, listener, stopFlag, usage);
        return usage;
    }

    private static void pumpStreamChunks(java.io.BufferedReader reader, StreamState st, ToolCallAssembler tools,
            StreamListener listener, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
            StreamUsage usage) throws Exception {
        String line;
        while ((line = reader.readLine()) != null) {
            if (stopFlag != null && stopFlag.get()) break;
            String payload = SseLine.payload(line);
            if (payload == null) continue;
            if (SseLine.isDone(payload)) { st.sawDone[0] = true; break; }
            JSONObject chunk;
            try { chunk = new JSONObject(payload); } catch (Exception e) { continue; }

            JSONObject usageChunk = chunk.optJSONObject("usage");
            if (usageChunk != null) {
                int upt = usageChunk.optInt("prompt_tokens", 0);
                int uct = usageChunk.optInt("completion_tokens", 0);
                int utt = usageChunk.optInt("total_tokens", 0);
                if (upt > 0) usage.prompt = upt;
                if (uct > 0) usage.completion = uct;
                if (utt > 0 || upt > 0 || uct > 0) usage.sawUsage = true;
            }
            parseStreamChunk(chunk, st, tools, listener);
        }
    }

    /** 上游 4xx 的处理：摘掉 stream_options 重发、工具被拒、其它 4xx 直接抛。 */
    private static HttpURLConnection resolveStreamError(String err, int code, AppSettings settings,
            String endpoint, JSONObject body, HttpURLConnection connection,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag, int iter, boolean sendTools)
            throws Exception {
        if (code == 400 && !HttpErrorRules.isRateLimited(code, err)) {
            android.util.Log.w("VC_USAGE", UpstreamCompatText.streamOptionsRejected(safeSnippet(err)));
            body.remove("stream_options");

            HttpURLConnection retry = (HttpURLConnection) new URL(endpoint).openConnection();
            registerActiveConn(stopFlag, retry);
            configureStreamPost(retry, settings, body);
            code = retry.getResponseCode();
            if (code >= 400) {
                String err2 = readAll(retry.getErrorStream());
                clearActiveConn(stopFlag, retry);
                retry.disconnect();
                if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, err2)) {
                    throw new ToolsUnsupportedException("HTTP " + code + " " + safeSnippet(err2));
                }
                throw new RuntimeException("HTTP " + code + " " + safeSnippet(err2));
            }
            clearActiveConn(stopFlag, connection);
            connection.disconnect();
            return retry;
        }
        if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, err)) {
            throw new ToolsUnsupportedException("HTTP " + code + " " + safeSnippet(err));
        } else {
            throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(err)));
        }
    }

    /** 解析一个 SSE chunk：choices / finish_reason / 思考增量 / 正文增量 / tool_calls。 */
    static void parseStreamChunk(JSONObject chunk, StreamState st, ToolCallAssembler tools,
            StreamListener listener) throws org.json.JSONException {
        final StringBuilder contentBuf = st.contentBuf;
        final StringBuilder reasoningBuf = st.reasoningBuf;
        final String[] finishReason = st.finishReason;
        final boolean[] sawFinish = st.sawFinish;
        final long sseStartAt = st.sseStartAt;
        final int[] cdCount = st.cdCount, cdMaxLen = st.cdMaxLen;
        final long[] cdFirstAt = st.cdFirstAt, cdLastAt = st.cdLastAt;
        final int[] rdCount = st.rdCount;

        JSONArray chs = chunk.optJSONArray("choices");
        if (chs == null || chs.length() == 0) return;
        String fr0 = chs.getJSONObject(0).optString("finish_reason", "");
        if (!fr0.isEmpty() && !"null".equals(fr0)) {
            finishReason[0] = fr0;
            sawFinish[0] = true;
        }
        JSONObject delta = chs.getJSONObject(0).optJSONObject("delta");
        if (delta == null) return;

        String rd = safeOptString(delta, "reasoning_content");
        if (rd.isEmpty()) rd = safeOptString(delta, "reasoning");
        if (!rd.isEmpty()) {
            reasoningBuf.append(rd);
            ++rdCount[0];
            if (listener != null) listener.onReasoningDelta(rd);
        }

        String cd = safeOptString(delta, "content");
        if (!cd.isEmpty()) {
            contentBuf.append(cd);
            ++cdCount[0];
            if (cd.length() > cdMaxLen[0]) cdMaxLen[0] = cd.length();
            long nowMs = System.currentTimeMillis();
            if (cdFirstAt[0] < 0) {
                cdFirstAt[0] = nowMs;
                android.util.Log.i("VC_SDIAG", StreamDiagText.firstContent(
                        nowMs - sseStartAt, cd.length(), safeSnippet(cd)));
            }
            cdLastAt[0] = nowMs;
            if (listener != null) {
                // 续写协议标记不能漏到界面上：模型可能回 <END 或 <END>，
                // 两种形态都要剥（只 replace 完整形态会漏掉缺右括号的）。
                String forUi = ReplyGuard.stripContinueMarkers(cd);
                if (!forUi.isEmpty()) listener.onContentDelta(forUi);
            }
        }

        JSONArray tcs = delta.optJSONArray("tool_calls");
        if (tcs != null) tools.acceptAll(tcs);
    }

    /** 一轮流结束后的诊断日志（正文增量条数、首末条时间、是否真是流式）。 */
    private static void logStreamDiag(StreamState st, int iter, StringBuilder contentBuf) {
        final long sseStartAt = st.sseStartAt;
        final int[] cdCount = st.cdCount, cdMaxLen = st.cdMaxLen;
        final long[] cdFirstAt = st.cdFirstAt, cdLastAt = st.cdLastAt;
        final int[] rdCount = st.rdCount;

        long dur = System.currentTimeMillis() - sseStartAt;
        long cdSpan = (cdFirstAt[0] > 0 && cdLastAt[0] > 0) ? (cdLastAt[0] - cdFirstAt[0]) : 0;
        android.util.Log.i("VC_SDIAG", StreamDiagText.summary(iter, dur, rdCount[0],
                cdCount[0], cdFirstAt[0] < 0 ? -1L : cdFirstAt[0] - sseStartAt,
                cdLastAt[0] < 0 ? -1L : cdLastAt[0] - sseStartAt, cdSpan,
                cdMaxLen[0], contentBuf.length()));
        if (cdCount[0] > 0 && cdCount[0] <= 3) {
            android.util.Log.w("VC_SDIAG", StreamDiagText.fewDeltas(cdCount[0]));
        } else if (cdCount[0] > 0 && cdSpan < 300 && cdCount[0] > 10) {
            android.util.Log.w("VC_SDIAG", StreamDiagText.burstDeltas(cdCount[0], cdSpan));
        }
    }

    /** 一轮流式请求里的可变状态（原来是一堆平行局部变量）。 */
    static final class StreamState {
        final StringBuilder contentBuf = new StringBuilder();
        final StringBuilder reasoningBuf = new StringBuilder();
        final String[] finishReason = {""};
        final boolean[] sawDone = {false};
        final boolean[] sawFinish = {false};
        final long sseStartAt = System.currentTimeMillis();
        final int[] cdCount = {0}, cdMaxLen = {0};
        final long[] cdFirstAt = {-1L}, cdLastAt = {-1L};
        final int[] rdCount = {0};
    }

    public static ChatResult chatWithTools(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations) throws Exception {
        return chatWithTools(settings, systemPrompt, history, userText, tools, handler,
                maxIterations, (String) null);
    }

    public static ChatResult chatWithTools(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, ToolHandler handler, int maxIterations, String imageBase64Png) throws Exception {
        String base = chatBase(settings);
        String endpoint = endpointFor(base, "/chat/completions");

        JSONArray messages = buildChatMessages(systemPrompt, history, userText, imageBase64Png);

        int iterations = Math.max(2, maxIterations);
        String lastReasoning = "";
        String toolLog = "";

        StringBuilder contentAll = new StringBuilder();

        int nudgedThisTurn = 0;
        for (int iter = 0; iter < iterations; iter++) {

            // 同流式版：最后一轮不发工具，强制它必须写正文（2026-10-17 修）。
            // 轮数 <= 2 时不启用（那种调用本来就只够一次工具）。
            boolean lastRound = iterations > 2 && iter == iterations - 1;
            boolean sendTools = tools != null && tools.length() > 0 && !lastRound;
            JSONObject body = buildChatBody(settings, messages, tools, sendTools);

            JSONObject message = postChatForMessage(settings, endpoint, body, iter, sendTools);

            JSONArray toolCalls = message.optJSONArray("tool_calls");
            if (sendTools && handler != null && toolCalls != null && toolCalls.length() > 0) {

                SyncToolRound round = runToolRoundSync(settings, messages, toolCalls, message,
                        contentAll, toolLog, lastReasoning, handler);
                toolLog = round.toolLog;
                lastReasoning = round.lastReasoning;
                continue;
            }

            String content = safeOptString(message, "content").trim();
            String reasoning = safeOptString(message, "reasoning_content").trim();
            if (reasoning.isEmpty()) reasoning = safeOptString(message, "reasoning").trim();
            if (!reasoning.isEmpty()) lastReasoning = reasoning;

            if (!content.isEmpty() && handler != null
                    && nudgedThisTurn < 2 && ReplyGuard.looksLikeAnnouncement(content)) {
                nudgedThisTurn = nudgeAnnouncement(messages, contentAll, content, nudgedThisTurn);
                continue;
            }

            if (!content.isEmpty()) {

                return buildChatResult(content, contentAll, reasoning, lastReasoning, toolLog);
            }
            messages.put(new JSONObject().put("role", "user").put("content", "Give your final answer in Chinese."));
        }

        return buildChatFallback(contentAll, lastReasoning, toolLog);
    }

    /** 请求体：模型、采样参数、工具清单、思考参数。 */
    private static JSONObject buildChatBody(AppSettings settings, JSONArray messages,
            JSONArray tools, boolean sendTools) throws Exception {
        JSONObject body = ChatBody.build(chatModel(settings), messages, false,
                settings.maxTokens, settings.temperature, settings.topP);
        if (sendTools) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }

        applyChatReasoning(body, settings, 0);
        if (settings.enableThinking && settings.enableDeepThinking) {
            body.put("thinking_budget", 20000);
        }
        return body;
    }

    /** 一轮非流式请求：建连、发 body、读回包，按原语义抛错并取出 assistant 消息。 */
    private static JSONObject postChatForMessage(AppSettings settings, String endpoint,
            JSONObject body, int iter, boolean sendTools) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(connection);
        String responseText;
        int code;
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(connTimeoutMs(settings, 20000));
            connection.setReadTimeout(readTimeoutMs(settings, 120000));
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + chatKey(settings).trim());
            OutputStream output = connection.getOutputStream();
            output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();
            code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            responseText = readAll(input);
        } finally {
            clearActiveConn(connection);
            connection.disconnect();
        }
        if (code >= 400) {

            if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, responseText)) {
                throw new ToolsUnsupportedException("HTTP " + code + " " + safeSnippet(responseText));
            }
            throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(responseText)));
        }
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new RuntimeException(AiResponseErrors.missingChoices());
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) throw new RuntimeException(AiResponseErrors.missingMessage());
        return message;
    }

    /** 一轮工具调用：回灌 assistant/tool 消息、执行 tool_calls、累积工具日志。 */
    private static SyncToolRound runToolRoundSync(AppSettings settings, JSONArray messages,
            JSONArray toolCalls, JSONObject message, StringBuilder contentAll, String toolLog,
            String lastReasoning, ToolHandler handler) throws Exception {
        String toolReasoning = safeOptString(message, "reasoning_content").trim();
        if (toolReasoning.isEmpty()) toolReasoning = safeOptString(message, "reasoning").trim();
        if (!toolReasoning.isEmpty()) lastReasoning = toolReasoning;
        JSONObject assistantMsg = new JSONObject();
        assistantMsg.put("role", "assistant");
        assistantMsg.put("content", safeOptString(message, "content"));
        assistantMsg.put("tool_calls", toolCalls);
        messages.put(assistantMsg);

        String roundText = safeOptString(message, "content").trim();
        if (!roundText.isEmpty()) {
            if (contentAll.length() > 0) contentAll.append("\n\n");
            contentAll.append(roundText);
        }
        for (int i = 0; i < toolCalls.length(); i++) {
            JSONObject call = toolCalls.getJSONObject(i);
            String id = safeOptString(call, "id");
            if (id.isEmpty()) id = "call_" + i;
            JSONObject fn = call.optJSONObject("function");
            String name = fn == null ? "" : safeOptString(fn, "name");
            String argStr = fn == null ? "{}" : safeOptString(fn, "arguments");
            if (argStr.isEmpty()) argStr = "{}";
            JSONObject args = parseToolArgs(argStr);
            String result = callTool(handler, name, args);

            toolLog = appendToolLog(toolLog, name, ToolSummary.argSummary(name, args), ToolSummary.resultSummary(name, result),
                    toolSource(name), ToolSummary.webDetail(name, result, TOOLS_DETAIL_CAP));
            // 同步一份到静态区：请求中途断了也能知道做过什么
            sLiveToolLog = toolLog;
            JSONObject toolMsg = new JSONObject();
            toolMsg.put("role", "tool");
            toolMsg.put("tool_call_id", id);
            toolMsg.put("content", result == null ? "" : result);
            messages.put(toolMsg);

            injectToolImageIfAny(settings, messages, result);
        }
        SyncToolRound round = new SyncToolRound();
        round.toolLog = toolLog;
        round.lastReasoning = lastReasoning;
        return round;
    }

    /** 「只说不做」的纠正回灌：把执行提醒塞回 messages。 */
    private static int nudgeAnnouncement(JSONArray messages, StringBuilder contentAll,
            String content, int nudgedThisTurn) throws Exception {
        nudgedThisTurn++;
        android.util.Log.i("VC_AGENT", UpstreamCompatText.lazyNudge(nudgedThisTurn,
                content.substring(0, Math.min(40, content.length()))));
        messages.put(new JSONObject().put("role", "assistant").put("content", content));
        messages.put(new JSONObject().put("role", "user").put("content",
                "The action you announced is still not actually finished — describing it in words does not count as doing it. "
                        + "**Call the appropriate tool immediately** and carry it through (use open_app/accessibility to get into the app, "
                        + "take_screenshot to see the screen); no more narrating in words, and no more asking for permission. "
                        + "When everything is done, report the result **in Chinese**."));

        if (contentAll.length() > 0) contentAll.append("\n\n");
        contentAll.append(content);
        return nudgedThisTurn;
    }

    /** 最终答复：拼正文、清伪造工具记录行、装结果。 */
    private static ChatResult buildChatResult(String content, StringBuilder contentAll,
            String reasoning, String lastReasoning, String toolLog) {
        String full = sanitizeFullContent(contentAll, content, toolLog);
        ChatResult r = new ChatResult(full, reasoning.isEmpty() ? lastReasoning : reasoning);
        r.toolLog = toolLog;
        return r;
    }

    /** 轮数用尽也没正文时的兜底结果。 */
    private static ChatResult buildChatFallback(StringBuilder contentAll, String lastReasoning,
            String toolLog) {
        ChatResult fallback = new ChatResult(contentAll.toString().trim(), lastReasoning);
        fallback.toolLog = toolLog;
        return fallback;
    }

    /** 一轮工具调用后的可变状态。 */
    private static final class SyncToolRound {
        String toolLog;
        String lastReasoning;
    }

    public static class GmSpeakResult {
        public String speech;
        public String thought;
        public int tokens;

        public int promptTokens;

        public int completionTokens;

        public int contextTokens;

        public long genMs;
        public String toolLog;
        public boolean viaNewSearch;

        public boolean repeatAborted;

        public final java.util.List<String> pulledExperts = new java.util.ArrayList<>();

        public final java.util.Map<String, String> pulledReasons = new java.util.HashMap<>();
        public boolean declaredSilent;

        public String repeatSample;
        public int repeatCount;

        public int toolFailCount;

        public boolean finalConfirmed;

        public String question;

        public boolean questionUrgent;

        public java.util.List<GmQuestion> questions = new java.util.ArrayList<>();

        public java.util.List<String> questionOptions = new java.util.ArrayList<>();

        public boolean questionMulti;

        public java.util.List<GmFeedbackItem> feedback = new java.util.ArrayList<>();
    }

    public static class GmFeedbackItem {

        public String category;
        public String title;
        public String detail;

        public String context;
        public GmFeedbackItem(String category, String title, String detail, String context) {
            this.category = category;
            this.title = title;
            this.detail = detail;
            this.context = context;
        }
    }

    public static class GmQuestion {
        public String text;
        public java.util.List<String> options = new java.util.ArrayList<>();
        public boolean multi;
        public GmQuestion(String text) { this.text = text; }
    }

    private static boolean looksLikePrivateThinking(String content) {
        return RoundSpeechText.looksLikePrivateThinking(content);
    }

    
    public static String nowText() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
        return String.format(java.util.Locale.CHINA,
                "%04d年%02d月%02d日 %02d:%02d 星期%s",
                c.get(java.util.Calendar.YEAR),
                c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH),
                c.get(java.util.Calendar.HOUR_OF_DAY),
                c.get(java.util.Calendar.MINUTE),
                wd[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]);
    }

    public static String timeLineForPrompt() {
        return "[Current time] " + nowText()
                + " (This is the live clock on your phone. Treat it as ground truth whenever an answer involves \"today\", \"now\" or \"recently\"; "
                + "derive exact times from it instead of guessing from training data.)\n"
                + "[Source-freshness discipline] Every web_search result carries a date (publish date; \"未知\" [unknown] when the source provides none). Check the date before relying on a result:\n"
                + "1. For information that **goes stale** — policies, prices, rates, platform rules, subsidies, versions, rankings — you must use recent sources. "
                + "If you only find old ones, search again with different keywords (try adding the year or \"最新\" [latest]); if truly only old sources exist, say so explicitly (\"this is the position as of year X and may have changed\") "
                + "instead of presenting it as the current rule.\n"
                + "2. For information that **does not go stale** — principles, methods, experience, history, case studies — older sources remain valid; do not dismiss them just for being old.\n"
                + "3. When citing a source, state how old it is (e.g. \"2024 data shows…\") so the user can judge whether it still applies.\n"
                + "4. To restrict the time range, pass the freshness parameter to web_search (format dN/mN/yN: d7 = last 7 days, m1 = last 1 month, y1 = last 1 year; omit = no limit).\n";
    }

    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,
                                                String roomTitle, String docRoleSpeech,
                                                String discussion,
                                                java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        return buildImplementationDoc(model, baseUrl, apiKey, roomTitle, docRoleSpeech, discussion, stopFlag, 0, null);
    }

    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,
                                                String roomTitle, String docRoleSpeech,
                                                String discussion,
                                                java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                                int thinkLevel) throws Exception {
        return buildImplementationDoc(model, baseUrl, apiKey, roomTitle, docRoleSpeech, discussion, stopFlag, thinkLevel, null);
    }

    public static String buildImplementationDoc(String model, String baseUrl, String apiKey,
                                                String roomTitle, String docRoleSpeech,
                                                String discussion,
                                                java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                                int thinkLevel, StreamListener streamListener) throws Exception {
        String base = isBlank(baseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : baseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");
        JSONObject body = buildDocRequestBody(model, baseUrl, roomTitle, docRoleSpeech, discussion,
                thinkLevel, streamListener != null);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            prepareDocConnection(connection, apiKey, body);
            throwIfDocHttpError(connection, apiKey, endpoint);
            if (streamListener == null) return readDocOnce(connection);
            return readDocStream(connection, stopFlag, streamListener);
        } finally {
            connection.disconnect();
        }
    }

    private static JSONObject buildDocRequestBody(String model, String baseUrl, String roomTitle,
                                                  String docRoleSpeech, String discussion,
                                                  int thinkLevel, boolean stream) throws Exception {
        final String sysText = ImplementationDocPrompt.build(timeLineForPrompt(), roomTitle, docRoleSpeech);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", sysText));
        messages.put(new JSONObject().put("role", "user").put("content",
                discussion == null ? "" : discussion));

        JSONObject body = new JSONObject();
        body.put("model", isBlank(model) ? "deepseek-v4-flash-0731" : model.trim());
        body.put("messages", messages);
        body.put("stream", stream);
        body.put("temperature", 0.3);

        body.put("max_tokens", 110000);

        ReasoningNegotiator.applyReasoning(body, baseUrl, model, thinkLevel, 0);
        return body;
    }

    private static void prepareDocConnection(HttpURLConnection connection, String apiKey, JSONObject body)
            throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(60000);
        connection.setReadTimeout(600000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + (isBlank(apiKey) ? "" : apiKey.trim()));
        OutputStream output = connection.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    private static void throwIfDocHttpError(HttpURLConnection connection, String apiKey, String endpoint)
            throws Exception {
        int code = connection.getResponseCode();
        if (code < 400) return;
        String err = readAll(connection.getErrorStream());

        if (code == 401 || code == 403) {
            boolean emptyKey = isBlank(apiKey);
            throw new RuntimeException(AiResponseErrors.authError(code, emptyKey, endpoint));
        }
        throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(err)));
    }

    private static String readDocOnce(HttpURLConnection connection) throws Exception {
        String responseText = readAll(connection.getInputStream());
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new RuntimeException(AiResponseErrors.missingChoices());
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) throw new RuntimeException(AiResponseErrors.missingMessage());
        String content = safeOptString(message, "content").trim();
        if (content.isEmpty()) throw new RuntimeException(AiResponseErrors.docEmpty());
        return content;
    }

    private static String readDocStream(HttpURLConnection connection,
                                        java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                        StreamListener streamListener) throws Exception {
        StringBuilder contentAll = new StringBuilder();
        StringBuilder reasoningAll = new StringBuilder();
        java.io.BufferedReader sseReader = new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        String sseLine;
        while ((sseLine = sseReader.readLine()) != null) {
            if (stopFlag != null && stopFlag.get()) break;
            String payload = SseLine.payload(sseLine);
            if (payload == null) continue;
            if (SseLine.isDone(payload)) break;
            JSONObject chunk;
            try { chunk = new JSONObject(payload); } catch (Exception ignore) { continue; }

            JSONObject errObj = chunk.optJSONObject("error");
            if (errObj != null) throwIfDocStreamError(errObj);
            JSONArray chs = chunk.optJSONArray("choices");
            if (chs == null || chs.length() == 0) continue;
            JSONObject delta = chs.getJSONObject(0).optJSONObject("delta");
            if (delta == null) continue;
            String rd = safeOptString(delta, "reasoning_content");
            if (rd.isEmpty()) rd = safeOptString(delta, "reasoning");
            if (!rd.isEmpty()) { reasoningAll.append(rd); streamListener.onReasoningDelta(rd); }
            String cd = safeOptString(delta, "content");
            if (!cd.isEmpty()) { contentAll.append(cd); streamListener.onContentDelta(cd); }
        }
        String content = contentAll.toString().trim();
        if (content.isEmpty()) throw new RuntimeException(AiResponseErrors.docEmpty());
        return content;
    }

    private static void throwIfDocStreamError(JSONObject errObj) {
        String em = safeOptString(errObj, "message");
        if (em.isEmpty()) em = errObj.toString();
        throw new RuntimeException(AiResponseErrors.upstreamErrorWithAdvice(em));
    }

    public static String distillUserPersona(String personaModel, String personaBaseUrl, String personaApiKey,
                                           String previousPersona, String dialogueText,
                                           int privateCount, int groupCount) throws Exception {
        return distillUserPersona(personaModel, personaBaseUrl, personaApiKey, previousPersona, dialogueText,
                privateCount, groupCount, 0);
    }

    public static String distillUserPersona(String personaModel, String personaBaseUrl, String personaApiKey,
                                           String previousPersona, String dialogueText,
                                           int privateCount, int groupCount, int thinkLevel) throws Exception {
        String base = isBlank(personaBaseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : personaBaseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");

        String sysPrompt = PersonaLibrary.buildDistillPrompt(privateCount, groupCount, previousPersona);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", sysPrompt));
        messages.put(new JSONObject().put("role", "user").put("content", dialogueText));

        JSONObject body = buildPersonaDistillBody(personaModel, base, messages, thinkLevel);

        return parsePersonaDistillResponse(postPersonaDistill(endpoint, personaApiKey, body.toString()));
    }

    private static JSONObject buildPersonaDistillBody(String personaModel, String base, JSONArray messages,
                                                      int thinkLevel) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", isBlank(personaModel) ? "deepseek-v4-flash-0731" : personaModel.trim());
        body.put("messages", messages);
        body.put("stream", false);
        body.put("temperature", 0.3);
        body.put("max_tokens", 110000);
        body.put("enable_thinking", false);
        // 蒸馏思考档位（用户 2026-10-13；0=关，保持原行为）。
        if (thinkLevel >= ReasoningNegotiator.LEVEL_LOW) {
            body.remove("enable_thinking");
            try { ReasoningNegotiator.applyReasoning(body, base, personaModel, thinkLevel, 0); }
            catch (Exception ignored) { }
        }
        return body;
    }

    private static String postPersonaDistill(String endpoint, String personaApiKey, String bodyJson) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(60000);
            connection.setReadTimeout(300000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + (isBlank(personaApiKey) ? "" : personaApiKey.trim()));
            OutputStream output = connection.getOutputStream();
            output.write(bodyJson.getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = readAll(input);
            if (code >= 400) throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(responseText)));
            return responseText;
        } finally {
            connection.disconnect();
        }
    }

    private static String parsePersonaDistillResponse(String responseText) throws Exception {
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new RuntimeException(AiResponseErrors.missingChoices());
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) throw new RuntimeException(AiResponseErrors.missingMessage());
        String content = safeOptString(message, "content").trim();
        // 开思考档位后，部分中转会把思考写进 content（带 <｜end▁of▁thinking｜> 分隔）；
        // 只取分隔符之后的部分，避免思考混进人格档案（压缩那边同样处理）。
        final String endThink = "<｜end▁of▁thinking｜>";
        int et = content.indexOf(endThink);
        if (et >= 0) content = content.substring(et + endThink.length()).trim();
        if (content.isEmpty()) throw new RuntimeException(AiResponseErrors.distillEmpty());
        return content;
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener) throws Exception {
        return groupChatSpeak(baseUrl, apiKey, model, memberName, memberRoleDesc, memberPrompt,
                roomContext, canSearch, maxOutputTokens, thinkLevel, stopFlag,
                searchToolHandler, listener, 0, 0);
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener,
            int goalBudgetTokens, int goalUsedTokens) throws Exception {
        return groupChatSpeak(baseUrl, apiKey, model, memberName, memberRoleDesc, memberPrompt,
                roomContext, canSearch, maxOutputTokens, thinkLevel, stopFlag,
                searchToolHandler, listener, goalBudgetTokens, goalUsedTokens, 0);
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener,
            int goalBudgetTokens, int goalUsedTokens, int langMode) throws Exception {
        return groupChatSpeak(baseUrl, apiKey, model, memberName, memberRoleDesc, memberPrompt,
                roomContext, canSearch, maxOutputTokens, thinkLevel, stopFlag,
                searchToolHandler, listener, goalBudgetTokens, goalUsedTokens, langMode, null, 0L, 0L);
    }

    public static class SpeakLimits {

        public int repeatLen = 500;

        public int repeatMinChars = 3000;

        public int repeatWindow = 2000;

        public int repeatMax = 3;

        public int toolMaxIter = 37;

        public int repeatRetry = 3;

        public static SpeakLimits defaults() { return new SpeakLimits(); }
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener,
            int goalBudgetTokens, int goalUsedTokens, int langMode,
            SpeakLimits limits, long toolMemUsedTok, long ownContextTokens) throws Exception {
        return groupChatSpeak(baseUrl, apiKey, model, memberName, memberRoleDesc, memberPrompt,
                roomContext, canSearch, maxOutputTokens, thinkLevel, stopFlag,
                searchToolHandler, listener, goalBudgetTokens, goalUsedTokens, langMode,
                limits, toolMemUsedTok, ownContextTokens, 0, null, false);
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener,
            int goalBudgetTokens, int goalUsedTokens, int langMode,
            SpeakLimits limits, long toolMemUsedTok, long ownContextTokens,
            int roundNo, String pullableNames, boolean minorityPhase) throws Exception {
        return groupChatSpeak(baseUrl, apiKey, model, memberName, memberRoleDesc, memberPrompt,
                roomContext, canSearch, maxOutputTokens, thinkLevel, stopFlag,
                searchToolHandler, listener, goalBudgetTokens, goalUsedTokens, langMode,
                limits, toolMemUsedTok, ownContextTokens, roundNo, pullableNames, minorityPhase, 0L);
    }

    public static GmSpeakResult groupChatSpeak(
            String baseUrl, String apiKey, String model,
            String memberName, String memberRoleDesc, String memberPrompt,
            String roomContext,
            boolean canSearch,
            int maxOutputTokens,
            int thinkLevel,
            java.util.concurrent.atomic.AtomicBoolean stopFlag,
            ToolHandler searchToolHandler,
            StreamListener listener,
            int goalBudgetTokens, int goalUsedTokens, int langMode,
            SpeakLimits limits, long toolMemUsedTok, long ownContextTokens,
            int roundNo, String pullableNames, boolean minorityPhase,
            long memStoreUsedTok) throws Exception {

        final SpeakLimits lim = limits == null ? SpeakLimits.defaults() : limits;

        final RepeatGuard.Params guardParams = buildSpeakGuardParams(lim);

        String base = isBlank(baseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : baseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");

        final String sysText = GmSpeakSupport.buildSpeakSystemText(
                memberName, memberRoleDesc, memberPrompt, langMode, canSearch,
                searchToolHandler != null, minorityPhase, pullableNames, lim.toolMaxIter,
                goalBudgetTokens, goalUsedTokens, ownContextTokens, toolMemUsedTok, memStoreUsedTok);

        JSONArray messages = GmSpeakSupport.buildSpeakMessages(sysText, roomContext);

        final SpeakToolState st = new SpeakToolState();

        final int maxIter = Math.max(1, Math.min(100, lim.toolMaxIter));

        final int fetchMax = 200;

        final RepeatGuard repeatGuard = new RepeatGuard(guardParams);

        final SpeakAccum acc = new SpeakAccum();

        return runSpeakLoop(endpoint, apiKey, model, base, thinkLevel, maxOutputTokens, messages,
                goalBudgetTokens, pullableNames, canSearch, searchToolHandler, listener, stopFlag,
                st, acc, maxIter, fetchMax, repeatGuard, sysText, roomContext);
    }

    /** 重复校验参数：长度/次数都有上下限，窗口至少是重复串的 3 倍。 */
    private static RepeatGuard.Params buildSpeakGuardParams(SpeakLimits lim) {
        final RepeatGuard.Params guardParams = new RepeatGuard.Params(
                Math.max(500, Math.min(200000, lim.repeatMinChars)),
                Math.max(100, Math.min(20000, lim.repeatLen)),
                0,
                Math.max(2, Math.min(100, lim.repeatMax)));
        guardParams.winChars = Math.max(guardParams.repLen * 3, Math.min(200000, lim.repeatWindow));
        return guardParams;
    }

    /** 群聊发言的主循环：每轮带工具流式一次，直到出结果或用完轮数。 */
    private static GmSpeakResult runSpeakLoop(String endpoint, String apiKey, String model, String base,
                                              int thinkLevel, int maxOutputTokens, JSONArray messages,
                                              int goalBudgetTokens, String pullableNames, boolean canSearch,
                                              ToolHandler searchToolHandler, StreamListener listener,
                                              java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                              SpeakToolState st, SpeakAccum acc, int maxIter, int fetchMax,
                                              RepeatGuard repeatGuard, String sysText, String roomContext)
            throws Exception {
        for (int iter = 0; iter < maxIter; iter++) {
            if ((stopFlag != null && stopFlag.get()) || acc.repeatAbort.get()) break;

            acc.toolsUnsupportedThisIter = false;

            JSONObject body = GmSpeakSupport.prepareSpeakBody(model, messages, maxOutputTokens, base, thinkLevel, acc);

            boolean sendTools = GmSpeakSupport.applySpeakToolset(body, goalBudgetTokens, pullableNames,
                    canSearch, searchToolHandler, acc);

            GmSpeakSupport.GmTurn turn = GmSpeakSupport.gmStreamTurn(endpoint, apiKey, body, acc.reasoningAll, repeatGuard,
                    acc.repeatAbort, sendTools, acc.usageWanted, listener, stopFlag);
            if (turn.retryWithoutUsage) { acc.usageWanted = false; iter--; continue; }
            if (turn.retryWithoutTools) { acc.toolsUnsupportedThisIter = true; iter--; continue; }
            StringBuilder contentBuf = turn.content;
            ToolCallAssembler toolAcc = turn.tools;

            GmSpeakSupport.applySpeakUsage(acc, turn);

            if (negotiateSpeakReasoning(acc, body, contentBuf, toolAcc, thinkLevel,
                    base, apiKey, model)) {
                continue;
            }

            if (sendTools && !toolAcc.isEmpty()) {
                if (runSpeakToolRound(acc, toolAcc, contentBuf, messages, st, searchToolHandler,
                        pullableNames, listener, fetchMax, stopFlag)) {
                    iter -= 1;
                }
                continue;
            }

            return GmSpeakSupport.buildSpeakResult(acc, st, contentBuf, sysText, roomContext, repeatGuard);
        }

        return GmSpeakSupport.buildEmptySpeakResult(acc, st, repeatGuard);
    }

    /**
     * 本轮思考协商：思考为空且无正文就换参数风格重试；有正文没思考就在后台探测正确参数。
     *
     * @return true 表示要换风格重来一轮
     */
    private static boolean negotiateSpeakReasoning(
            SpeakAccum acc, JSONObject body, StringBuilder contentBuf, ToolCallAssembler toolAcc,
            int thinkLevel, String base, String apiKey, String model) throws Exception {
        final String gcReasoning = acc.reasoningAll.toString().trim();
        if (contentBuf.length() == 0 && toolAcc.isEmpty()
                && ReasoningNegotiator.shouldRetry(thinkLevel, gcReasoning.length(),
                        acc.gcAttempt, base, model)) {
            ReasoningNegotiator.Applied next = ReasoningNegotiator.applyReasoning(
                    body, base, model, thinkLevel, acc.gcAttempt + 1);
            if (next != null) {
                android.util.Log.i("VC_REASON",
                        StreamDiagText.groupReasoningRetry(next.style.id, acc.gcAttempt + 2));
                acc.gcAttempt++;
                acc.gcStyle = next.style;
                acc.gcValueIndex = next.valueIndex;
                acc.reasoningAll.setLength(0);
                return true;
            }
        }
        if (contentBuf.length() > 0 && gcReasoning.isEmpty()
                && thinkLevel >= ReasoningNegotiator.LEVEL_LOW) {
            android.util.Log.i("VC_REASON", StreamDiagText.groupReasoningProbe());

            probeReasoningAsync(base, apiKey, model, thinkLevel, true);
        }

        if (gcReasoning.length() > 0 && acc.gcStyle != null) {
            ReasoningNegotiator.rememberSuccess(base, model, acc.gcStyle, acc.gcValueIndex);
        }
        return false;
    }

    /**
     * 工具轮：把上游返回的工具调用逐个执行，结果回填到 messages。
     *
     * @return true 表示这一轮只做了抓取，调用方要把 iter 回退再跑一轮
     */
    private static boolean runSpeakToolRound(
            SpeakAccum acc, ToolCallAssembler toolAcc, StringBuilder contentBuf, JSONArray messages,
            SpeakToolState st, ToolHandler searchToolHandler, String pullableNames,
            StreamListener listener, int fetchMax,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag)
            throws org.json.JSONException {
        boolean retryRound = false;
        JSONObject assistantMsg = toolAcc.toAssistantMessage(contentBuf.toString());
        messages.put(assistantMsg);
        JSONArray toolCalls = assistantMsg.optJSONArray("tool_calls");
        for (int i = 0; i < toolCalls.length(); i++) {
            JSONObject call = toolCalls.getJSONObject(i);
            String id = call.optString("id", "call_" + i);
            JSONObject fn = call.optJSONObject("function");
            final String name = fn == null ? "" : fn.optString("name", "");
            String argStr = fn == null ? "{}" : fn.optString("arguments", "{}");
            JSONObject args = parseToolArgs(argStr);
            if (listener != null) listener.onToolStart(name, ToolSummary.argSummary(name, args));
            String result = dispatchSpeakTool(name, args, st, searchToolHandler,
                    pullableNames, stopFlag);
            if (listener != null) listener.onToolEnd(name, ToolSummary.resultSummary(name, result));

            if (GmToolRules.countsAsToolFailure(name, result)) ++acc.toolFailCount;
            acc.toolLog = appendToolLog(acc.toolLog, name, ToolSummary.argSummary(name, args), ToolSummary.resultSummary(name, result),
                    toolSource(name), ToolSummary.webDetail(name, result, TOOLS_DETAIL_CAP));
            JSONObject toolMsg = new JSONObject();
            toolMsg.put("role", "tool");
            toolMsg.put("tool_call_id", id);
            toolMsg.put("content", result == null ? "" : result);
            messages.put(toolMsg);
        }

        if (st.fetchInThisRound > 0 && !st.roundHadOtherTool && st.fetchToolCount < fetchMax) {
            retryRound = true;
        } else if (st.fetchToolCount >= fetchMax) {
            messages.put(new JSONObject().put("role", "user")
                    .put("content", "（本轮抓取次数已达上限 " + fetchMax
                            + " 次，请基于已取回的资料给出结论。）"));
        }
        st.fetchInThisRound = 0;
        st.roundHadOtherTool = false;

        appendParsedRound(acc.allSpeech, acc.allThought, contentBuf.toString().trim());
        return retryRound;
    }

    /** 正常收尾：把累计的发言、思考、token、提问、反馈拼成结果。 */
    
    /** 群聊成员一轮发言里的可变累计状态（跨工具轮累加）。 */
    static final class SpeakAccum {
        String toolLog = "";
        int toolFailCount = 0;
        final StringBuilder reasoningAll = new StringBuilder();
        final StringBuilder allSpeech = new StringBuilder();
        final StringBuilder allThought = new StringBuilder();
        ReasoningNegotiator.Style gcStyle = null;
        int gcValueIndex = 0;
        int gcAttempt = 0;
        int accPromptTokens = 0;
        int accCompletionTokens = 0;
        int accTotalTokens = 0;
        boolean sawUsage = false;
        boolean usageWanted = true;
        boolean sendTools = false;
        int lastPromptTokens = 0;
        long accGenMs = 0L;
        boolean repeatTripped = false;
        final java.util.concurrent.atomic.AtomicBoolean repeatAbort =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        boolean toolsUnsupportedThisIter = false;
    }

    public static JSONArray buildAdminTools() {
        return AdminToolCatalog.build();
    }

    /** 把一轮正文按「思考/发言」切分后追加到累计缓冲（工具轮与收尾轮共用）。 */
    static void appendParsedRound(StringBuilder allSpeech, StringBuilder allThought, String rawContent) {
        GmSpeakSupport.appendParsedRound(allSpeech, allThought, rawContent);
    }

    /** token 用量、退化与工具失败计数的统一落点（正常收尾与轮次用尽共用）。 */
    static void fillSpeakMeta(GmSpeakResult r, int prompt, int completion, int total,
            int context, long genMs, boolean repeatTripped, RepeatGuard repeatGuard, int toolFailCount) {
        GmSpeakSupport.fillSpeakMeta(r, prompt, completion, total, context, genMs,
                repeatTripped, repeatGuard, toolFailCount);
    }

    /** 提问列表 → 结果字段。{@code numbered} 只在正常收尾时为 true（多条时加序号）。 */
    static void fillQuestions(GmSpeakResult r, java.util.List<GmQuestion> questions, boolean numbered) {
        GmSpeakSupport.fillQuestions(r, questions, numbered);
    }

    static void fillFeedback(GmSpeakResult r, java.util.List<GmFeedbackItem> feedback) {
        GmSpeakSupport.fillFeedback(r, feedback);
    }

    static void fillPulled(GmSpeakResult r, java.util.List<String> pulled,
            java.util.Map<String, String> reasons) {
        GmSpeakSupport.fillPulled(r, pulled, reasons);
    }

    
    /** 群聊成员一次发言里，工具调用产生的全部副作用。 */
    static final class SpeakToolState {
        final java.util.List<GmQuestion> questions = new java.util.ArrayList<>();
        final java.util.List<String> pulled = new java.util.ArrayList<>();
        final java.util.Map<String, String> pullReasons = new java.util.HashMap<>();
        final java.util.List<GmFeedbackItem> feedback = new java.util.ArrayList<>();
        boolean confirmed;
        boolean passedRound;
        String passReason = "";
        boolean viaNewSearch;
        int fetchToolCount;
        int fetchInThisRound;
        boolean roundHadOtherTool;
    }

    /** 群聊成员的一次工具调用：本地工具就地处理，联网/档案类交给 {@code handler}。 */
    static String dispatchSpeakTool(String name, JSONObject args, SpeakToolState st,
            ToolHandler handler, String pullableNames,
            java.util.concurrent.atomic.AtomicBoolean stopFlag) {
        return GmSpeakSupport.dispatchSpeakTool(name, args, st, handler, pullableNames, stopFlag);
    }

    public static String buildAdminSystemPrompt(String roomTitle, int expertCount, int activeCount) {
        return AdminSystemPrompt.build(timeLineForPrompt(), roomTitle, expertCount, activeCount);
    }

    public static int estimateTokensText(String text) {
        return TextBudget.estimateTokens(text);
    }

    public static String testModel(String baseUrl, String apiKey, String model) {
        return AiModelCatalog.testModel(baseUrl, apiKey, model);
    }

    public static java.util.List<String> fetchModelList(String baseUrl, String apiKey) throws Exception {
        return AiModelCatalog.fetchModelList(baseUrl, apiKey);
    }
}
