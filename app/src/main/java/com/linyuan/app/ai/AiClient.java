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

    static void setLiveToolLog(String value) {
        sLiveToolLog = value;
    }

    static String toolSource(String name) {
        if ("web_search".equals(name)) return AiWebSearch.LAST_SEARCH_SOURCE == null ? "" : AiWebSearch.LAST_SEARCH_SOURCE;
        if ("fetch_url".equals(name)) return AiWebFetch.LAST_FETCH_SOURCE == null ? "" : AiWebFetch.LAST_FETCH_SOURCE;
        return "";
    }

    public static final String MARK_WEBSEARCH = ToolLogLine.MARK_WEBSEARCH;
    public static final String MARK_FALLBACK = ToolLogLine.MARK_FALLBACK;

    static String appendToolLog(String existing, String name, String argSummary, String resultSummary) {
        return appendToolLog(existing, name, argSummary, resultSummary, "");
    }

    static String appendToolLog(String existing, String name, String argSummary, String resultSummary, String source) {
        return appendToolLog(existing, name, argSummary, resultSummary, source, null);
    }

    static String appendToolLog(String existing, String name, String argSummary,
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

    static int connTimeoutMs(AppSettings s, int def) {
        int v = s == null ? 0 : s.connectTimeout;
        return v > 0 ? v : def;
    }

    static int readTimeoutMs(AppSettings s, int def) {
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
        return AiChatCore.chat(settings, userText, memories, history, imageBase64Png);
    }

    /** 把长期记忆与常驻指示拼成提示词里的记忆段（记忆关闭时为空）。已外提到 AiChatCore。 */

    /** 发请求并解析本轮结果：4xx 抛 RuntimeException，缺 choices / message / 空正文都算失败。 */

    public static String transcribeWav(AppSettings settings, File wavFile) throws Exception {
        return VoiceGateway.transcribeWav(settings, wavFile);
    }

    public static String synthesize(AppSettings settings, String text, File outputFile) throws Exception {
        return VoiceGateway.synthesize(settings, text, outputFile);
    }

    private static String pick(String value, String fallback) {
        return isBlank(value) ? fallback : value;
    }

    static final ThreadLocal<Object> GEN_TOKEN = new ThreadLocal<>();

    public static void bindGenerationToken(Object token) {
        if (token == null) GEN_TOKEN.remove();
        else GEN_TOKEN.set(token);
    }

    public static void clearGenerationToken() {
        GEN_TOKEN.remove();
    }

    static final java.util.Map<Object, java.util.Set<HttpURLConnection>> ACTIVE_CONNS =
            java.util.Collections.synchronizedMap(
                    new java.util.IdentityHashMap<Object, java.util.Set<HttpURLConnection>>());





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

        return AiChatCore.direct(baseUrl, apiKey, model, systemPrompt, history, userText,
                tools, maxIterations, handler, thinkLevel);
    }

    public static String simpleChat(String baseUrl, String apiKey, String bodyJson) throws Exception {
        return AiChatCore.simpleChat(baseUrl, apiKey, bodyJson);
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

    static JSONObject parseToolArgs(String argStr) {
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

    static String callTool(ToolHandler handler, String name, JSONObject args) {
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

    static void appendHistoryMessage(JSONArray messages, AppDatabase.MessageItem item) throws Exception {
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

    static String stripMarkers(String content) {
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

    static JSONObject multimodalUserMessage(String userText, String imageBase64Png) throws Exception {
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
        AiChatStream.injectToolImageIfAny(settings, messages, toolResult);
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
        return AiChatStream.run(settings, systemPrompt, history, userText, tools, handler,
                maxIterations, listener, stopFlag, imageBase64Png);
    }

    /** 回复被截断：排一次续写；返回 true 表示本轮要继续。 */

    /** 回复被截断：排一次续写；返回 true 表示本轮要继续。 */

    /** 用户暂停：已经生成的那段要留下。 */

    /** 本轮思考：累计进 reasoningAll，并回传最新的 lastReasoning。 */

    /** 续写：上一段被上游掐断时，把它拼回本段开头。 */

    /** 续写回灌：把上一段和「接着写」的追问塞回 messages。 */

    /** 纠正回灌：这一轮被判「只说不做」时，把纠正语塞回 messages。 */

    /** 最终答复里的思考：优先用累计的思考，没有就用本轮的。 */

    /** 最终答复正文：接上之前的内容，并清掉伪造的工具记录行。 */
    static String sanitizeFullContent(StringBuilder contentAll, String content, String toolLog) {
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

    /** 轮数用尽也没正文时的兜底结果。 */

    /** 一轮流式请求的全部产物；HTTP 建连、SSE 解析、用量统计都收在这里。 */
    static final class StreamTurn {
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

    /** 执行本轮 tool_calls 的实现已外提到 AiChatStream。 */

    /** 轮数用光仍无正文：撤掉工具、把已查到的资料带上再要一次结论；失败返回空串。 */


    static final class StreamUsage {
        int prompt;
        int completion;
        boolean sawUsage;
    }


    /** 流中断的处理：用户主动停 → stopped；否则只有「已收到内容 + IO 异常」才算截断，其他照旧抛。 */

    /** 把流式状态照抄进返回值（含中断/截断时已经收到的部分）。 */



    /** 上游 4xx 的处理：摘掉 stream_options 重发、工具被拒、其它 4xx 直接抛。 */

    /** 解析一个 SSE chunk：choices / finish_reason / 思考增量 / 正文增量 / tool_calls。 */

    /** 一轮流结束后的诊断日志（正文增量条数、首末条时间、是否真是流式）。 */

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
        return AiChatSync.run(settings, systemPrompt, history, userText, tools, handler,
                maxIterations, imageBase64Png);
    }

    /** 非流式工具回合的请求体与执行已外提到 AiChatSync。 */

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
        return PersonaDistillClient.buildImplementationDoc(model, baseUrl, apiKey, roomTitle,
                docRoleSpeech, discussion, stopFlag, thinkLevel, streamListener);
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
        return PersonaDistillClient.distill(personaModel, personaBaseUrl, personaApiKey,
                previousPersona, dialogueText, privateCount, groupCount, thinkLevel);
    }

    /** 蒸馏请求体、HTTP 与响应解析已外提到 PersonaDistillClient。 */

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

            if (GmSpeakTurn.negotiateSpeakReasoning(acc, body, contentBuf, toolAcc, thinkLevel,
                    base, apiKey, model)) {
                continue;
            }

            if (sendTools && !toolAcc.isEmpty()) {
                if (GmSpeakTurn.runSpeakToolRound(acc, toolAcc, contentBuf, messages, st, searchToolHandler,
                        pullableNames, listener, fetchMax, stopFlag)) {
                    iter -= 1;
                }
                continue;
            }

            return GmSpeakSupport.buildSpeakResult(acc, st, contentBuf, sysText, roomContext, repeatGuard);
        }

        return GmSpeakSupport.buildEmptySpeakResult(acc, st, repeatGuard);
    }

    /** 本轮思考协商已外提到 GmSpeakTurn。 */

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
