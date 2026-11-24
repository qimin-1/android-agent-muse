package com.linyuan.app.ai;

import android.util.Log;


import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 群聊成员发言的请求构建、SSE 传输、工具派发与结果装配（r632 从 {@link AiClient} 外提）。
 *
 * <p>公开入口（{@code groupChatSpeak} 及其重载）仍留在 AiClient；这里只承接那些「一轮发言」
 * 级别的纯流程：请求体/工具清单、{@code gmStreamTurn} 的流式读取、结果字段填充、
 * 以及本地工具（问用户、拉人、上报、沉默、收敛）的就地处理。
 *
 * <p>注意：{@code SpeakAccum}/{@code SpeakToolState} 这两个累计状态仍由 AiClient 持有，
 * 因为它们同时被外层的发言循环与工具轮使用。
 */
final class GmSpeakSupport {

    private GmSpeakSupport() {
    }

    /** 群聊一次流式请求的产物；retry* 表示「参数不兼容，同一轮重发」。 */
    static final class GmTurn {
        final StringBuilder content = new StringBuilder();
        final ToolCallAssembler tools = new ToolCallAssembler();
        int promptTokens;
        int completionTokens;
        int totalTokens;
        boolean sawUsage;
        long startedAt;
        long firstTokenAt = -1L;
        long lastTokenAt = -1L;
        boolean retryWithoutUsage;
        boolean retryWithoutTools;
        boolean repeatTripped;
    }

    // ==================== 请求构建 ====================

    /** 每轮请求体：按需带用量字段，再按思考档位挑写法（协商结果记在 acc 上）。 */
    static JSONObject prepareSpeakBody(String model, JSONArray messages, int maxOutputTokens,
                                       String base, int thinkLevel, AiClient.SpeakAccum acc) throws Exception {
        JSONObject body = buildSpeakRequestBody(model, messages, maxOutputTokens, acc.usageWanted);
        ReasoningNegotiator.Applied gcApplied =
                ReasoningNegotiator.applyReasoning(body, base, model, thinkLevel, acc.gcAttempt);
        acc.gcStyle = gcApplied == null ? null : gcApplied.style;
        acc.gcValueIndex = gcApplied == null ? 0 : gcApplied.valueIndex;
        return body;
    }

    /** 本轮挂哪些工具：求助（有预算）、网页（有搜索）、点名（有人可拉）。 */
    static boolean applySpeakToolset(JSONObject body, int goalBudgetTokens, String pullableNames,
                                     boolean canSearch, AiClient.ToolHandler searchToolHandler,
                                     AiClient.SpeakAccum acc) throws Exception {
        boolean wantAskUser = goalBudgetTokens > 0;
        boolean wantPull = pullableNames != null && !pullableNames.trim().isEmpty();
        boolean wantWeb = canSearch && searchToolHandler != null;
        return applySpeakTools(body, wantAskUser, wantWeb, wantPull, pullableNames,
                acc.toolsUnsupportedThisIter);
    }

    /** 把这一轮的用量与生成耗时累进总账。 */
    static void applySpeakUsage(AiClient.SpeakAccum acc, GmTurn turn) {
        if (turn.sawUsage) {
            acc.sawUsage = true;
        }
        if (turn.repeatTripped) {
            acc.repeatTripped = true;
        }

        acc.accPromptTokens += turn.promptTokens;
        acc.accCompletionTokens += turn.completionTokens;
        acc.accTotalTokens += turn.totalTokens;

        if (turn.promptTokens > 0) {
            acc.lastPromptTokens = turn.promptTokens;
        }

        if (turn.startedAt > 0L && turn.lastTokenAt > turn.startedAt) {
            acc.accGenMs += (turn.lastTokenAt - turn.startedAt);
        }
    }

    /** 群聊成员发言一轮的系统提示词：身份、语言、阶段、工具预算都在这里定。 */
    static String buildSpeakSystemText(
            String memberName, String memberRoleDesc, String memberPrompt,
            int langMode, boolean canSearch, boolean hasSearchTools, boolean minorityPhase,
            String pullableNames, int toolMaxIter, int goalBudgetTokens, int goalUsedTokens,
            long ownContextTokens, long toolMemUsedTok, long memStoreUsedTok) {
        GmSpeakPrompt.Params promptParams = new GmSpeakPrompt.Params();
        promptParams.timeLine = AiClient.timeLineForPrompt();
        promptParams.memberName = memberName;
        promptParams.memberRoleDesc = memberRoleDesc;
        promptParams.memberPrompt = memberPrompt;
        promptParams.langMode = langMode;
        promptParams.canSearch = canSearch;
        promptParams.hasSearchTools = hasSearchTools;
        promptParams.minorityPhase = minorityPhase;
        promptParams.pullableNames = pullableNames;
        promptParams.toolMaxIter = toolMaxIter;
        promptParams.goalBudgetTokens = goalBudgetTokens;
        promptParams.goalUsedTokens = goalUsedTokens;
        promptParams.ownContextTokens = ownContextTokens;
        promptParams.toolMemUsedTok = toolMemUsedTok;
        promptParams.memStoreUsedTok = memStoreUsedTok;
        return GmSpeakPrompt.build(promptParams);
    }

    /** 一轮发言的初始对话：系统提示词 + 当前群聊记录。 */
    static JSONArray buildSpeakMessages(String sysText, String roomContext)
            throws org.json.JSONException {
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", sysText));
        messages.put(new JSONObject().put("role", "user").put("content",
                "【当前群聊记录】\n" + (roomContext == null ? "" : roomContext)
                        + "\n\nGive your 思考 and 发言 in the required format (or choose not to speak)."));
        return messages;
    }

    /** 一轮发言的请求体：模型参数与用量上报开关。 */
    static JSONObject buildSpeakRequestBody(
            String model, JSONArray messages, int maxOutputTokens, boolean usageWanted)
            throws org.json.JSONException {
        JSONObject body = new JSONObject();
        body.put("model", AiClient.isBlank(model) ? "deepseek-v4-flash-0731" : model.trim());
        body.put("messages", messages);
        body.put("stream", true);
        body.put("max_tokens", maxOutputTokens > 0 ? maxOutputTokens : 110000);
        body.put("temperature", 0.7);

        if (usageWanted) {
            JSONObject streamOpts = new JSONObject();
            try { streamOpts.put("include_usage", true); } catch (Exception ignored) { }
            body.put("stream_options", streamOpts);
        }
        return body;
    }

    /** 请求体里挂工具清单；返回这一轮是否真的带上了工具。 */
    static boolean applySpeakTools(JSONObject body, boolean wantAskUser,
            boolean wantWeb, boolean wantPull, String pullableNames,
            boolean toolsUnsupportedThisIter)
            throws org.json.JSONException {
        boolean sendTools = (wantAskUser || wantWeb || wantPull) && !toolsUnsupportedThisIter;
        if (sendTools) {
            body.put("tools", buildSpeakTools(wantAskUser, wantWeb, wantPull, pullableNames));
            body.put("tool_choice", "auto");
        }
        return sendTools;
    }

    /** 群聊成员本轮要发的工具清单：问用户那套、联网、拉人。 */
    static JSONArray buildSpeakTools(boolean wantAskUser, boolean wantWeb,
                                     boolean wantPull, String pullableNames)
            throws org.json.JSONException {
        return SpeakToolCatalog.buildSpeakTools(wantAskUser, wantWeb, wantPull, pullableNames);
    }

    // ==================== 结果装配 ====================

    static AiClient.GmSpeakResult buildSpeakResult(
            AiClient.SpeakAccum acc, AiClient.SpeakToolState st, StringBuilder contentBuf,
            String sysText, String roomContext, RepeatGuard repeatGuard) {
        appendParsedRound(acc.allSpeech, acc.allThought, contentBuf.toString().trim());
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();

        r.speech = acc.allSpeech.toString().trim();
        r.thought = acc.allThought.toString().trim();

        String nativeThought = acc.reasoningAll.toString().trim();
        if (!nativeThought.isEmpty()) {
            r.thought = r.thought.isEmpty() ? nativeThought : (nativeThought + "\n" + r.thought);
        }

        r.declaredSilent = r.speech.isEmpty() && !r.thought.isEmpty();

        fillSpeakMeta(r, acc.accPromptTokens, acc.accCompletionTokens, acc.accTotalTokens,
                acc.lastPromptTokens, acc.accGenMs, acc.repeatTripped, repeatGuard, acc.toolFailCount);
        if (!acc.sawUsage) {

            if (r.promptTokens <= 0) {
                r.promptTokens = AiClient.estimateTokensText(sysText)
                        + AiClient.estimateTokensText(roomContext == null ? "" : roomContext);
            }
            if (r.completionTokens <= 0) {
                r.completionTokens = AiClient.estimateTokensText(
                        (r.speech == null ? "" : r.speech)
                                + (r.thought == null ? "" : r.thought));
            }
            r.tokens = r.promptTokens + r.completionTokens;
            if (r.contextTokens <= 0) {
                r.contextTokens = r.promptTokens;
            }
        }
        r.toolLog = acc.toolLog;
        r.viaNewSearch = st.viaNewSearch;

        if (st.confirmed) {
            r.finalConfirmed = true;
        }

        if (st.passedRound) {
            r.declaredSilent = true;
            r.speech = "";
            if (!st.passReason.isEmpty()) {

                r.thought = r.thought.isEmpty() ? st.passReason
                        : (st.passReason + "\n" + r.thought);
            }
        }

        fillPulled(r, st.pulled, st.pullReasons);
        fillQuestions(r, st.questions, true);
        fillFeedback(r, st.feedback);
        return r;
    }

    /** 轮次用尽（被停止 / 工具轮跑满）时的兜底收尾。 */
    static AiClient.GmSpeakResult buildEmptySpeakResult(
            AiClient.SpeakAccum acc, AiClient.SpeakToolState st, RepeatGuard repeatGuard) {
        AiClient.GmSpeakResult empty = new AiClient.GmSpeakResult();

        empty.speech = acc.allSpeech.toString().trim();
        if (empty.speech.isEmpty()) {
            empty.thought = "（本轮搜索后未给出发言）";
        } else {

            String accThought = acc.allThought.toString().trim();
            empty.thought = accThought.isEmpty()
                    ? "（本轮工具轮次用尽，未再补充）"
                    : (accThought + "\n\n（本轮工具轮次用尽，未再补充）");
        }

        empty.declaredSilent = empty.speech.isEmpty();

        fillSpeakMeta(empty, acc.accPromptTokens, acc.accCompletionTokens, acc.accTotalTokens,
                acc.lastPromptTokens, acc.accGenMs, acc.repeatTripped, repeatGuard, acc.toolFailCount);
        empty.toolLog = acc.toolLog;
        empty.viaNewSearch = st.viaNewSearch;
        fillQuestions(empty, st.questions, false);
        fillFeedback(empty, st.feedback);
        fillPulled(empty, st.pulled, st.pullReasons);
        return empty;
    }

    /** 把一轮正文按「思考/发言」切分后追加到累计缓冲（工具轮与收尾轮共用）。 */
    static void appendParsedRound(StringBuilder allSpeech, StringBuilder allThought, String rawContent) {
        RoundSpeechText.Result rt = RoundSpeechText.parse(rawContent);
        if (rt.speech != null && !rt.speech.trim().isEmpty()) {
            if (allSpeech.length() > 0) {
                allSpeech.append("\n\n");
            }
            allSpeech.append(rt.speech.trim());
        }
        if (rt.thought != null && !rt.thought.trim().isEmpty()) {
            if (allThought.length() > 0) {
                allThought.append("\n\n");
            }
            allThought.append(rt.thought.trim());
        }
    }

    /** token 用量、退化与工具失败计数的统一落点（正常收尾与轮次用尽共用）。 */
    static void fillSpeakMeta(AiClient.GmSpeakResult r, int prompt, int completion, int total,
            int context, long genMs, boolean repeatTripped, RepeatGuard repeatGuard, int toolFailCount) {
        r.promptTokens = prompt;
        r.completionTokens = completion;
        r.tokens = total;
        r.contextTokens = context;
        r.genMs = genMs;
        r.repeatAborted = repeatTripped;
        r.toolFailCount = toolFailCount;
        if (repeatTripped) {
            r.repeatSample = repeatGuard.hitSample();
            r.repeatCount = repeatGuard.hitCount();
        }
    }

    /** 提问列表 → 结果字段。{@code numbered} 只在正常收尾时为 true（多条时加序号）。 */
    static void fillQuestions(AiClient.GmSpeakResult r, List<AiClient.GmQuestion> questions, boolean numbered) {
        if (questions == null || questions.isEmpty()) {
            return;
        }
        r.questions.clear();
        r.questions.addAll(questions);
        StringBuilder qb = new StringBuilder();
        for (int qi = 0; qi < questions.size(); qi++) {
            if (qi > 0) {
                qb.append("\n");
            }
            if (numbered && questions.size() > 1) {
                qb.append(qi + 1).append(". ");
            }
            qb.append(questions.get(qi).text);
        }
        r.question = qb.toString().trim();
        AiClient.GmQuestion headQ = r.questions.get(0);
        r.questionOptions = new java.util.ArrayList<>(headQ.options);
        r.questionMulti = headQ.multi;
    }

    static void fillFeedback(AiClient.GmSpeakResult r, List<AiClient.GmFeedbackItem> feedback) {
        if (feedback == null || feedback.isEmpty()) {
            return;
        }
        r.feedback.clear();
        r.feedback.addAll(feedback);
    }

    static void fillPulled(AiClient.GmSpeakResult r, java.util.List<String> pulled,
            java.util.Map<String, String> reasons) {
        r.pulledExperts.clear();
        r.pulledExperts.addAll(pulled);
        r.pulledReasons.clear();
        r.pulledReasons.putAll(reasons);
    }

    // ==================== 流式传输 ====================

    /** 群聊成员的一次请求：建连、降级重发判定、SSE 解析、用量与退化检测。 */
    static GmTurn gmStreamTurn(String endpoint, String apiKey, JSONObject body,
            StringBuilder reasoningAll, RepeatGuard repeatGuard,
            java.util.concurrent.atomic.AtomicBoolean repeatAbort,
            boolean sendTools, boolean usageWanted, AiClient.StreamListener listener,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        GmTurn turn = new GmTurn();
        turn.startedAt = System.currentTimeMillis();
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            writeGmRequest(connection, apiKey, body);

            int code = connection.getResponseCode();
            if (code >= 400) {
                String err = AiClient.readAll(connection.getErrorStream());

                if (handleGmHttpError(code, err, usageWanted, sendTools, turn)) {
                    return turn;
                }
            }

            java.io.BufferedReader sseReader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
            pumpGmChunks(sseReader, turn, reasoningAll, repeatGuard, repeatAbort, listener, stopFlag);
        } finally {
            connection.disconnect();
        }
        return turn;
    }

    private static void writeGmRequest(HttpURLConnection connection, String apiKey, JSONObject body)
            throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(60000);
        connection.setReadTimeout(180000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + (AiClient.isBlank(apiKey) ? "" : apiKey.trim()));
        OutputStream output = connection.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    private static boolean handleGmHttpError(int code, String err, boolean usageWanted, boolean sendTools,
                                             GmTurn turn) {
        if (usageWanted && code == 400 && !HttpErrorRules.isRateLimited(code, err)) {
            Log.w("VC_GROUP", UpstreamCompatText.relayStreamOptionsRejected(code));
            turn.retryWithoutUsage = true;
            return true;
        }

        if (sendTools && !HttpErrorRules.isRateLimited(code, err)
                && HttpErrorRules.isToolsRejection(code, err)) {
            Log.w("VC_GROUP", UpstreamCompatText.toolsRejected(code));
            turn.retryWithoutTools = true;
            return true;
        }

        int cooldown = HttpErrorRules.parseCooldownSeconds(err);
        if (cooldown > 0) {
            throw new RuntimeException("HTTP " + code + " @@CD:" + cooldown + " " + AiClient.safeSnippet(err));
        }
        throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(err)));
    }

    private static void pumpGmChunks(java.io.BufferedReader sseReader, GmTurn turn, StringBuilder reasoningAll,
            RepeatGuard repeatGuard, java.util.concurrent.atomic.AtomicBoolean repeatAbort,
            AiClient.StreamListener listener, final java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        String sseLine;
        while ((sseLine = sseReader.readLine()) != null) {
            if ((stopFlag != null && stopFlag.get()) || repeatAbort.get()) {
                break;
            }
            String payload = SseLine.payload(sseLine);
            if (payload == null) {
                continue;
            }
            if (SseLine.isDone(payload)) {
                break;
            }
            JSONObject chunk;
            try {
                chunk = new JSONObject(payload);
            } catch (Exception ignore) {
                continue;
            }

            if (chunk.optJSONObject("error") != null) {
                JSONObject eo = chunk.optJSONObject("error");
                String em = AiClient.safeOptString(eo, "message");
                if (em.isEmpty()) {
                    em = eo.toString();
                }
                throw new RuntimeException(AiResponseErrors.upstreamError(em));
            }
            JSONArray chs = chunk.optJSONArray("choices");
            if (chs != null && chs.length() > 0) {
                JSONObject delta = chs.getJSONObject(0).optJSONObject("delta");
                if (delta != null) {
                    applyGmDelta(turn, delta, reasoningAll, repeatGuard, repeatAbort, listener);
                }
            }

            JSONObject usageChunk = chunk.optJSONObject("usage");
            if (usageChunk != null) {
                applyGmUsage(turn, usageChunk);
            }
        }
    }

    private static void applyGmDelta(GmTurn turn, JSONObject delta, StringBuilder reasoningAll,
            RepeatGuard repeatGuard, java.util.concurrent.atomic.AtomicBoolean repeatAbort,
            AiClient.StreamListener listener) {
        String rd = AiClient.safeOptString(delta, "reasoning_content");
        if (rd.isEmpty()) {
            rd = AiClient.safeOptString(delta, "reasoning");
        }
        if (!rd.isEmpty()) {
            reasoningAll.append(rd);
            if (listener != null) {
                listener.onReasoningDelta(rd);
            }
        }
        String cd = AiClient.safeOptString(delta, "content");
        if (!cd.isEmpty()) {
            turn.content.append(cd);
            if (listener != null) {
                listener.onContentDelta(cd);
            }
        }

        if (repeatGuard != null && !repeatGuard.isTripped()) {
            boolean justTripped = false;
            if (!rd.isEmpty()) {
                justTripped = repeatGuard.append(rd);
            }
            if (!justTripped && !cd.isEmpty()) {
                justTripped = repeatGuard.append(cd);
            }
            if (justTripped) {
                turn.repeatTripped = true;
                repeatAbort.set(true);
                Log.w("VC_GROUP", UpstreamCompatText.groupRepeat(repeatGuard.hitCount(),
                        repeatGuard.hitSample().replace("\n", " ")));
            }
        }

        if (!rd.isEmpty() || !cd.isEmpty()) {
            long nowMs = System.currentTimeMillis();
            if (turn.firstTokenAt < 0L) {
                turn.firstTokenAt = nowMs;
            }
            turn.lastTokenAt = nowMs;
        }
        JSONArray tcs = delta.optJSONArray("tool_calls");
        if (tcs != null) {
            turn.tools.acceptAll(tcs);
        }
    }

    private static void applyGmUsage(GmTurn turn, JSONObject usageChunk) {
        int pt = usageChunk.optInt("prompt_tokens", 0);
        int ct = usageChunk.optInt("completion_tokens", 0);
        int tt = usageChunk.optInt("total_tokens", 0);
        if (pt > 0) {
            turn.promptTokens = pt;
        }
        if (ct > 0) {
            turn.completionTokens = ct;
        }
        if (tt > 0) {
            turn.totalTokens = tt;
        } else if (pt > 0 || ct > 0) {
            turn.totalTokens = pt + ct;
        }
        if (pt > 0 || ct > 0 || tt > 0) {
            turn.sawUsage = true;
        }
    }

    // ==================== 工具派发 ====================

    /** 群聊成员的一次工具调用：本地工具就地处理，联网/档案类交给 {@code handler}。 */
    static String dispatchSpeakTool(String name, JSONObject args, AiClient.SpeakToolState st,
            AiClient.ToolHandler handler, String pullableNames,
            java.util.concurrent.atomic.AtomicBoolean stopFlag) {
        countFetchTool(name, st);
        if (args.has(AiClient.ARGS_BROKEN_KEY)) {
            return AiClient.argsBrokenJson(args);
        }

        if ("pull_expert".equals(name)) {
            return handlePullExpert(args, st, pullableNames);
        }
        if ("ask_user".equals(name)) {
            return handleAskUser(args, st);
        }
        if ("confirm_convergence".equals(name)) {
            return handleConfirmConvergence(name, args, st, handler);
        }
        if ("pass_round".equals(name)) {
            return handlePassRound(args, st);
        }
        if ("report_to_user".equals(name)) {
            return handleReportToUser(args, st);
        }
        return handleWebTool(name, args, st, handler, stopFlag);
    }

    /** 抓取类工具（fetch_url 与用户档案）单独计数，其余工具算「本轮用过别的工具」。 */
    private static void countFetchTool(String name, AiClient.SpeakToolState st) {
        if ("fetch_url".equals(name) || "search_user_archive".equals(name)
                || "fetch_user_archive".equals(name)) {
            ++st.fetchToolCount;
            ++st.fetchInThisRound;
        } else {
            st.roundHadOtherTool = true;
        }
    }

    /** pull_expert：把已经确认并离场的专家拉回讨论。 */
    private static String handlePullExpert(JSONObject args, AiClient.SpeakToolState st, String pullableNames) {
        String pName = stripAsides(AiClient.safeOptString(args, "name")).trim();
        String pReason = stripAsides(AiClient.safeOptString(args, "reason")).trim();
        if (pName.isEmpty()) {
            return GmToolReplies.pullEmptyName();
        }
        if (!nameInList(pullableNames, pName)) {
            return GmToolReplies.pullNotInList(pName);
        }
        if (st.pulled.size() >= 5) {
            return GmToolReplies.pullLimit();
        }
        if (st.pulled.contains(pName)) {
            return GmToolReplies.pullAlready(pName);
        }
        st.pulled.add(pName);
        if (!pReason.isEmpty()) {
            st.pullReasons.put(pName, pReason);
        }
        return GmToolReplies.pullScheduled(pName);
    }

    /** ask_user：记一条待用户拍板的问题（汇总进询问稿）。 */
    private static String handleAskUser(JSONObject args, AiClient.SpeakToolState st) {
        String qText = stripAsides(AiClient.safeOptString(args, "question"));
        String opts = AiClient.safeOptString(args, "options");
        boolean multi = args.optBoolean("multi", false);
        if (qText.isEmpty()) {
            return GmToolReplies.askEmpty();
        }
        if (st.questions.size() >= 8) {
            return GmToolReplies.askLimit();
        }
        AiClient.GmQuestion gq = new AiClient.GmQuestion(qText);
        if (!opts.isEmpty()) {
            applyOptions(gq, multi, opts);
        }
        st.questions.add(gq);
        return GmToolReplies.askRecorded();
    }

    /** confirm_convergence：走群工具通道确认收敛。 */
    private static String handleConfirmConvergence(String name, JSONObject args, AiClient.SpeakToolState st,
                                                   AiClient.ToolHandler handler) {
        String rr;
        try {
            rr = (handler == null) ? AiClient.toolErrorJson(GmToolReplies.confirmUnsupported())
                    : handler.handle(name, args);
        } catch (Exception e) {
            rr = AiClient.toolErrorJson(e.getMessage());
        }
        if (rr == null || rr.trim().isEmpty()) {
            rr = AiClient.toolErrorJson(GmToolReplies.confirmNoResult());
        }
        boolean okConf = false;
        try { okConf = new JSONObject(rr).optBoolean("success", false); } catch (Exception ignored) { }
        if (okConf) {
            st.confirmed = true;
        }
        return rr;
    }

    /** pass_round：这一轮我沉默。 */
    private static String handlePassRound(JSONObject args, AiClient.SpeakToolState st) {
        st.passedRound = true;
        String prReason = stripAsides(AiClient.safeOptString(args, "reason")).trim();
        if (!prReason.isEmpty()) {
            st.passReason = prReason;
        }
        return GmToolReplies.passRecorded();
    }

    /** report_to_user：给用户提一条反馈（不打断讨论）。 */
    private static String handleReportToUser(JSONObject args, AiClient.SpeakToolState st) {
        String cat = GmToolRules.feedbackCategory(AiClient.safeOptString(args, "category"));
        String title = stripAsides(AiClient.safeOptString(args, "title")).trim();
        String detail = stripAsides(AiClient.safeOptString(args, "detail")).trim();
        String ctxTag = AiClient.safeOptString(args, "context").trim();
        if (title.isEmpty() && detail.isEmpty()) {
            return GmToolReplies.reportEmpty();
        }
        if (st.feedback.size() >= 5) {
            return GmToolReplies.reportLimit();
        }
        if (title.isEmpty()) {
            title = detail.length() > 30 ? detail.substring(0, 30) + "…" : detail;
        }
        st.feedback.add(new AiClient.GmFeedbackItem(cat, title, detail, ctxTag));
        return GmToolReplies.reportRecorded();
    }

    /** 联网与档案类工具：交给 handler（带搜索限流）。 */
    private static String handleWebTool(String name, JSONObject args, AiClient.SpeakToolState st,
            AiClient.ToolHandler handler, java.util.concurrent.atomic.AtomicBoolean stopFlag) {
        if ("websearch".equals(AiClient.toolSource(name))) {
            st.viaNewSearch = true;
        }
        try {
            String rr = handler == null ? AiClient.toolErrorJson(GmToolReplies.webNotConfigured())
                    : AiWebSearch.withSearchLimit(() -> {
                        try { return handler.handle(name, args); }
                        catch (Exception e) { return AiClient.toolErrorJson(e.getMessage()); }
                    }, stopFlag);
            return rr == null ? GmToolReplies.webCanceled() : rr;
        } catch (Exception e) {
            return AiClient.toolErrorJson(e.getMessage());
        }
    }

    private static boolean nameInList(String list, String name) {
        if (list == null || list.isEmpty() || name == null || name.isEmpty()) {
            return false;
        }
        for (String ln : list.split("\n")) {
            if (ln.trim().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static void applyOptions(AiClient.GmQuestion g, boolean multi, String raw) {
        if (g == null || raw == null) {
            return;
        }
        String body = raw.trim();
        if (body.isEmpty()) {
            return;
        }

        String[] parts = body.contains("|") ? body.split("\\|")
                : (body.split("[A-Za-z]\\s*[\\u3001\\.]").length >= 3 ? body.split("(?=[A-Za-z]\\s*[\\u3001\\.])")
                                                                       : body.split("[\\uff0c,\\uff1b;]"));
        for (String part : parts) {
            String s = part == null ? "" : part.trim();

            s = s.replaceFirst("^[A-Za-z0-9]\\s*[\\u3001.\\u3002\\)\\uff09]\\s*", "").trim();
            s = s.replaceAll("[\\uff0c,\\uff1b;]+$", "").trim();
            if (!s.isEmpty() && !g.options.contains(s)) {
                g.options.add(s);
            }
        }
        g.multi = multi;
        if (g.options.size() < 2) {
            g.options.clear();
            g.multi = false;
        }
    }

    private static String stripAsides(String text) {
        if (text == null) {
            return "";
        }
        String t = text;

        t = t.replaceAll("[（(][^）)\\n]*(?:其他人|其他角色|别让用户|别轮着打扰|一次问清|一并提出|攒一波)[^）)\\n]*[）)]", "");

        t = t.replaceAll("(?m)^\\s*[^\\n？?]*(?:其他人如有疑问|其他角色如还有疑问|别轮着打扰用户)[^\\n]*$", "");

        t = t.replace("**", "");
        return t.trim();
    }
}