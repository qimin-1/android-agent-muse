package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

import static com.linyuan.app.ai.AiClient.appendToolLog;
import static com.linyuan.app.ai.AiClient.appendHistoryMessage;
import static com.linyuan.app.ai.AiClient.callTool;
import static com.linyuan.app.ai.AiClient.chatBase;
import static com.linyuan.app.ai.AiClient.chatKey;
import static com.linyuan.app.ai.AiClient.chatModel;
import static com.linyuan.app.ai.AiClient.describeImage;
import static com.linyuan.app.ai.AiClient.endpointFor;
import static com.linyuan.app.ai.AiClient.fileToBase64Jpeg;
import static com.linyuan.app.ai.AiClient.multimodalUserMessage;
import static com.linyuan.app.ai.AiClient.parseToolArgs;
import static com.linyuan.app.ai.AiClient.probeReasoningAsync;
import static com.linyuan.app.ai.AiClient.setLiveToolLog;
import static com.linyuan.app.ai.AiClient.thinkingLevelOf;
import static com.linyuan.app.ai.AiClient.toolSource;

/**
 * V3-032：主对话的流式回合与工具轮回灌。
 *
 * <p>从 AiClient 外提：一轮 SSE 请求、思考/续写/纠正分支、工具执行与消息回灌、最终结果装配。
 * 只搬实现，公开签名与调用顺序不变；跨类用到的静态工具通过显式 static import 复用。
 */
final class AiChatStream {

    private AiChatStream() {
    }

    static AiClient.ChatResult run(AppSettings settings, String systemPrompt,
            List<AppDatabase.MessageItem> history, String userText,
            JSONArray tools, AiClient.ToolHandler handler, int maxIterations, AiClient.StreamListener listener,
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

        int accPrompt = 0;
        int accCompletion = 0;
        final int[] lastPromptTok = {0};
        boolean sawUsageAny = false;
        for (int iter = 0; iter < iterations; iter++) {

            if (stopFlag != null && stopFlag.get()) {
                break;
            }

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

            AiClient.StreamTurn turn = AiStreamIo.streamTurn(settings, endpoint, body, listener, stopFlag, iter, sendTools);
            if (turn.stopped) {
                AiStreamIo.appendStoppedContent(contentAll, turn);
                android.util.Log.i("VC_STREAM", StreamDiagText.pausedKept(turn.content.length()));
                break;
            }
            TurnData td = new TurnData(turn, lastPromptTok);
            accPrompt += td.reqPrompt;
            accCompletion += td.reqCompletion;
            sawUsageAny |= td.sawUsage;

            String reasoning = td.reasoningBuf.toString().trim();

            ReasoningNegotiator.Applied retryStyle = retryReasoningStyle(settings, body, td.contentBuf,
                    reasoning, floatAttempt);
            if (retryStyle != null) {
                floatStyle = retryStyle.style;
                floatValueIndex = retryStyle.valueIndex;
                floatAttempt++;

                continue;
            }
            probeMissingReasoning(settings, td.contentBuf, reasoning);
            lastReasoning = AiStreamIo.appendStreamReasoning(reasoningAll, reasoning, lastReasoning,
                    floatStyle, floatValueIndex, settings, listener);

            if (sendTools && handler != null && !td.toolAcc.isEmpty()) {
                toolLog = runToolRound(settings, messages, td.toolAcc, td.contentBuf, contentAll,
                        handler, listener, stopFlag, toolLog);
                continue;
            }

            RoundStep step = evaluateRound(td, carry, completeConfirmed, continueRounds, maxContinues,
                    messages, listener, toolLog, sendTools, handler != null, nudgedThisTurn, contentAll, stopFlag);
            if (step.again) {
                continue;
            }
            if (!step.content.isEmpty()) {
                return finishStream(td, step.content, contentAll, reasoningAll, reasoning, lastReasoning,
                        toolLog, accPrompt, lastPromptTok, accCompletion, continueRounds, step.roundCut, maxContinues);
            }
            messages.put(new JSONObject().put("role", "user").put("content", "Give your final answer in Chinese."));
        }

        // 最后一道保险（2026-10-17 加）：整轮跑完还是没写正文，就撤掉工具、
        // 把已经查到的结果带上，再要一次结论。子智能体那条路早有同样的兜底
        //（"去掉工具，带着资料要一次结论"），主助手/唤醒轮一直缺这一个。
        return finishFallback(settings, systemPrompt, userText, tools, handler, stopFlag,
                contentAll, reasoningAll, lastReasoning, toolLog, accPrompt, lastPromptTok, accCompletion,
                continueRounds);
    }

    /** 一次流式回合的可变输出：正文/思考/工具分片与结束原因。 */
    private static final class TurnData {
        final StringBuilder contentBuf;
        final StringBuilder reasoningBuf;
        final ToolCallAssembler toolAcc;
        final String[] finishReason;
        final boolean[] sawDone;
        final boolean[] sawFinish;
        final int reqPrompt;
        final int reqCompletion;
        final boolean sawUsage;

        TurnData(AiClient.StreamTurn turn, int[] lastPromptTok) {
            contentBuf = new StringBuilder(turn.content);
            reasoningBuf = new StringBuilder(turn.reasoning);
            toolAcc = turn.tools;
            finishReason = new String[]{turn.finishReason};
            sawDone = new boolean[]{turn.sawDone};
            sawFinish = new boolean[]{turn.sawFinish};
            reqPrompt = turn.prompt;
            reqCompletion = turn.completion;
            sawUsage = turn.sawUsage;
            if (reqPrompt > 0) {
                lastPromptTok[0] = reqPrompt;
            }
        }
    }

    /** 一轮正文的去向：续写/纠正是否触发，以及合并后的正文与截断判定。 */
    private static final class RoundStep {
        final boolean again;
        final String content;
        final boolean roundCut;

        RoundStep(boolean again, String content, boolean roundCut) {
            this.again = again;
            this.content = content;
            this.roundCut = roundCut;
        }
    }

    /** 合并 carry 正文、判断是否被截断，再按续写/纠正规则决定是否再来一轮。 */
    private static RoundStep evaluateRound(TurnData td, StringBuilder carry, boolean[] completeConfirmed,
            int[] continueRounds, int maxContinues, JSONArray messages, AiClient.StreamListener listener,
            String toolLog, boolean sendTools, boolean hasHandler, int[] nudgedThisTurn,
            StringBuilder contentAll, java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        String content = td.contentBuf.toString().trim();
        content = AiStreamIo.mergeCarriedContent(carry, td.contentBuf, completeConfirmed, content);

        // 上游说"我说完了"（DONE/finish_reason），不代表内容真的说完了 ——
        // 实测遇到过正文停在「…还是你有」这种半句话上，上游却正常收尾。
        // 所以"内容看起来没写完"要单独成一条判据，不受流状态影响（见 ReplyCut）。
        boolean roundCut = ReplyCut.roundCut(content, completeConfirmed[0],
                stopFlag != null && stopFlag.get(), td.finishReason[0], td.sawDone[0], td.sawFinish[0]);
        boolean again = AiStreamIo.startContinuation(content, roundCut, td.contentBuf.length() > 0,
                continueRounds, maxContinues, carry, messages, td.finishReason, td.sawDone, listener);
        if (!again) {
            again = AiStreamIo.nudgeReplyIfNeeded(content, toolLog, sendTools, hasHandler,
                    !td.toolAcc.isEmpty(), nudgedThisTurn, contentAll, messages, listener);
        }
        return new RoundStep(again, content, roundCut);
    }

    /** 有正文时的收尾：思考取舍、长度告警、清洗与结果装配。 */
    private static AiClient.ChatResult finishStream(TurnData td, String content, StringBuilder contentAll,
            StringBuilder reasoningAll, String reasoning, String lastReasoning, String toolLog,
            int accPrompt, int[] lastPromptTok, int accCompletion, int[] continueRounds,
            boolean roundCut, int maxContinues) {
        String fullReasoning = AiStreamIo.resolveFullReasoning(reasoningAll, reasoning, lastReasoning);

        if ("length".equals(td.finishReason[0])) {
            android.util.Log.w("VC_AGENT", StreamDiagText.maxTokensCut());
        }

        String full = AiClient.sanitizeFullContent(contentAll, content, toolLog);
        return AiStreamIo.buildChatStreamResult(full, fullReasoning, toolLog, accPrompt, lastPromptTok,
                accCompletion, td.finishReason, continueRounds, roundCut, maxContinues);
    }

    /** 轮次用尽仍无正文：撤工具再要一次结论，然后按兜底装配返回。 */
    private static AiClient.ChatResult finishFallback(AppSettings settings, String systemPrompt,
            String userText, JSONArray tools, AiClient.ToolHandler handler,
            java.util.concurrent.atomic.AtomicBoolean stopFlag, StringBuilder contentAll,
            StringBuilder reasoningAll, String lastReasoning, String toolLog, int accPrompt,
            int[] lastPromptTok, int accCompletion, int[] continueRounds) throws Exception {
        AiStreamIo.applyNoContentFallback(settings, systemPrompt, userText, toolLog, contentAll, tools, handler, stopFlag);

        return AiStreamIo.buildChatStreamFallback(contentAll, reasoningAll, lastReasoning, toolLog, accPrompt,
                lastPromptTok, accCompletion, continueRounds);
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
    static JSONArray buildChatMessages(String systemPrompt,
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
    static ReasoningNegotiator.Applied applyChatReasoning(JSONObject body,
            AppSettings settings, int floatAttempt) throws Exception {
        ReasoningNegotiator.Applied floatApplied = ReasoningNegotiator.applyReasoning(
                body, chatBase(settings), chatModel(settings), thinkingLevelOf(settings), floatAttempt);
        return floatApplied;
    }

    /** 执行本轮 tool_calls：回灌 assistant/tool 消息、跑工具、记日志；返回更新后的 toolLog。 */
    private static String runToolRound(AppSettings settings, JSONArray messages, ToolCallAssembler toolAcc,
            StringBuilder contentBuf, StringBuilder contentAll, AiClient.ToolHandler handler,
            AiClient.StreamListener listener, java.util.concurrent.atomic.AtomicBoolean stopFlag,
            String toolLog) throws Exception {
        JSONObject assistantMsg = toolAcc.toAssistantMessage(contentBuf.toString());
        messages.put(assistantMsg);
        JSONArray toolCalls = assistantMsg.optJSONArray("tool_calls");

        if (contentBuf.length() > 0) {
            String roundText = contentBuf.toString().trim();
            if (!roundText.isEmpty()) {
                if (contentAll.length() > 0) {
                    contentAll.append("\n\n");
                }
                contentAll.append(roundText);
            }
        }
        for (int i = 0; i < toolCalls.length(); i++) {

            if (stopFlag != null && stopFlag.get()) {
                break;
            }
            JSONObject call = toolCalls.getJSONObject(i);
            String id = call.optString("id", "call_" + i);
            JSONObject fn = call.optJSONObject("function");
            String name = fn == null ? "" : fn.optString("name", "");
            String argStr = fn == null ? "{}" : fn.optString("arguments", "{}");
            JSONObject args = parseToolArgs(argStr);

            if (listener != null) {
                listener.onToolStart(name, ToolSummary.argSummary(name, args));
            }
            String result = callTool(handler, name, args);

            if (listener != null) {
                listener.onToolEnd(name, ToolSummary.resultSummary(name, result));
            }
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
        return toolLog;
    }

    static void injectToolImageIfAny(AppSettings settings, JSONArray messages, String toolResult) {

        if (toolResult == null || toolResult.isEmpty()) {
            return;
        }
        if (messages == null) {
            return;
        }
        String path = toolImagePathFromResult(toolResult);
        if (path == null || path.trim().isEmpty()) {
            return;
        }
        final String p = path.trim();
        android.util.Log.i("VC_IMG", ImageLogText.found(p));

        String b64 = fileToBase64Jpeg(p, 1024, 80);
        if (b64 == null) {
            android.util.Log.w("VC_IMG", ImageLogText.readFailed(p));
            appendUserNote(messages, "(The screenshot was saved to " + p + ", but reading the image data failed — you cannot see the screen.)");
            return;
        }

        if (settings != null && settings.visionUseMainModel && attachImageToMainModel(messages, b64)) {
            return;
        }

        describeImageForTool(messages, settings, b64, p);
    }

    private static String toolImagePathFromResult(String toolResult) {
        try {
            JSONObject o = new JSONObject(toolResult);
            return o.optString(AiClient.KEY_VISION_IMAGE, "");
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
}