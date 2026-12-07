package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

import static com.linyuan.app.ai.AiClient.appendParsedRound;
import static com.linyuan.app.ai.AiClient.appendToolLog;
import static com.linyuan.app.ai.AiClient.dispatchSpeakTool;
import static com.linyuan.app.ai.AiClient.parseToolArgs;
import static com.linyuan.app.ai.AiClient.probeReasoningAsync;
import static com.linyuan.app.ai.AiClient.toolSource;

/**
 * V3-032：群聊成员发言里的两段轮次逻辑。
 *
 * <p>从 AiClient 外提：本轮的思考协商（换风格重试/后台探测）与工具轮执行（回灌 tool 消息、
 * 抓取轮判断）。只搬实现，调用点与返回语义不变。
 */
final class GmSpeakTurn {

    private GmSpeakTurn() {
    }

    /**
     * 本轮思考协商：思考为空且无正文就换参数风格重试；有正文没思考就在后台探测正确参数。
     *
     * @return true 表示要换风格重来一轮
     */
    static boolean negotiateSpeakReasoning(
            AiClient.SpeakAccum acc, JSONObject body, StringBuilder contentBuf, ToolCallAssembler toolAcc,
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
    static boolean runSpeakToolRound(
            AiClient.SpeakAccum acc, ToolCallAssembler toolAcc, StringBuilder contentBuf, JSONArray messages,
            AiClient.SpeakToolState st, AiClient.ToolHandler searchToolHandler, String pullableNames,
            AiClient.StreamListener listener, int fetchMax,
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
            if (listener != null) {
                listener.onToolStart(name, ToolSummary.argSummary(name, args));
            }
            String result = dispatchSpeakTool(name, args, st, searchToolHandler,
                    pullableNames, stopFlag);
            if (listener != null) {
                listener.onToolEnd(name, ToolSummary.resultSummary(name, result));
            }

            if (GmToolRules.countsAsToolFailure(name, result)) {
                ++acc.toolFailCount;
            }
            acc.toolLog = appendToolLog(acc.toolLog, name, ToolSummary.argSummary(name, args), ToolSummary.resultSummary(name, result),
                    toolSource(name), ToolSummary.webDetail(name, result, AiClient.TOOLS_DETAIL_CAP));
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
}