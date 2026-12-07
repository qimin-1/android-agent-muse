package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

import static com.linyuan.app.ai.AiClient.appendToolLog;
import static com.linyuan.app.ai.AiClient.callTool;
import static com.linyuan.app.ai.AiClient.chatBase;
import static com.linyuan.app.ai.AiClient.chatModel;
import static com.linyuan.app.ai.AiClient.endpointFor;
import static com.linyuan.app.ai.AiClient.injectToolImageIfAny;
import static com.linyuan.app.ai.AiClient.parseToolArgs;
import static com.linyuan.app.ai.AiClient.safeOptString;
import static com.linyuan.app.ai.AiClient.setLiveToolLog;
import static com.linyuan.app.ai.AiClient.toolSource;

/**
 * V3-032：主对话的非流式工具回合。
 *
 * <p>从 AiClient 外提：chatWithTools 的轮次循环、请求体装配、非流式工具回报。
 * 只搬实现，公开签名与调用顺序不变。
 */
final class AiChatSync {

    private AiChatSync() {
    }

    static AiClient.ChatResult run(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, AiClient.ToolHandler handler, int maxIterations,
            String imageBase64Png) throws Exception {
        String base = chatBase(settings);
        String endpoint = endpointFor(base, "/chat/completions");

        JSONArray messages = AiChatStream.buildChatMessages(systemPrompt, history, userText, imageBase64Png);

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

            JSONObject message = AiHttpIo.postChatForMessage(settings, endpoint, body, iter, sendTools);

            JSONArray toolCalls = message.optJSONArray("tool_calls");
            if (sendTools && handler != null && toolCalls != null && toolCalls.length() > 0) {

                SyncToolRound round = runToolRoundSync(settings, messages, toolCalls, message,
                        contentAll, toolLog, lastReasoning, handler);
                toolLog = round.toolLog;
                lastReasoning = round.lastReasoning;
                continue;
            }

            String content = safeOptString(message, "content").trim();
            String reasoning = messageReasoning(message);
            if (!reasoning.isEmpty()) {
                lastReasoning = reasoning;
            }

            if (!content.isEmpty() && handler != null
                    && nudgedThisTurn < 2 && ReplyGuard.looksLikeAnnouncement(content)) {
                nudgedThisTurn = AiStreamIo.nudgeAnnouncement(messages, contentAll, content, nudgedThisTurn);
                continue;
            }

            if (!content.isEmpty()) {

                return AiStreamIo.buildChatResult(content, contentAll, reasoning, lastReasoning, toolLog);
            }
            messages.put(new JSONObject().put("role", "user").put("content", "Give your final answer in Chinese."));
        }

        return AiStreamIo.buildChatFallback(contentAll, lastReasoning, toolLog);
    }

    /** 取本轮思考文本：标准字段缺失时退回 reasoning。 */
    private static String messageReasoning(JSONObject message) {
        String reasoning = safeOptString(message, "reasoning_content").trim();
        if (reasoning.isEmpty()) {
            reasoning = safeOptString(message, "reasoning").trim();
        }
        return reasoning;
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

        AiChatStream.applyChatReasoning(body, settings, 0);
        if (settings.enableThinking && settings.enableDeepThinking) {
            body.put("thinking_budget", 20000);
        }
        return body;
    }

    /** 一轮工具调用：回灌 assistant/tool 消息、执行 tool_calls、累积工具日志。 */
    private static SyncToolRound runToolRoundSync(AppSettings settings, JSONArray messages,
            JSONArray toolCalls, JSONObject message, StringBuilder contentAll, String toolLog,
            String lastReasoning, AiClient.ToolHandler handler) throws Exception {
        String toolReasoning = safeOptString(message, "reasoning_content").trim();
        if (toolReasoning.isEmpty()) {
            toolReasoning = safeOptString(message, "reasoning").trim();
        }
        if (!toolReasoning.isEmpty()) {
            lastReasoning = toolReasoning;
        }
        JSONObject assistantMsg = new JSONObject();
        assistantMsg.put("role", "assistant");
        assistantMsg.put("content", safeOptString(message, "content"));
        assistantMsg.put("tool_calls", toolCalls);
        messages.put(assistantMsg);

        String roundText = safeOptString(message, "content").trim();
        if (!roundText.isEmpty()) {
            if (contentAll.length() > 0) {
                contentAll.append("\n\n");
            }
            contentAll.append(roundText);
        }
        for (int i = 0; i < toolCalls.length(); i++) {
            JSONObject call = toolCalls.getJSONObject(i);
            String id = safeOptString(call, "id");
            if (id.isEmpty()) {
                id = "call_" + i;
            }
            JSONObject fn = call.optJSONObject("function");
            String name = fn == null ? "" : safeOptString(fn, "name");
            String argStr = fn == null ? "{}" : safeOptString(fn, "arguments");
            if (argStr.isEmpty()) {
                argStr = "{}";
            }
            JSONObject args = parseToolArgs(argStr);
            String result = callTool(handler, name, args);

            toolLog = appendToolLog(toolLog, name, ToolSummary.argSummary(name, args), ToolSummary.resultSummary(name, result),
                    toolSource(name), ToolSummary.webDetail(name, result, AiClient.TOOLS_DETAIL_CAP));
            // 同步一份到静态区：请求中途断了也能知道做过什么
            setLiveToolLog(toolLog);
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

    /** 一轮工具调用后的可变状态。 */
    private static final class SyncToolRound {
        String toolLog;
        String lastReasoning;
    }
}