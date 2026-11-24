package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** 流式/非流式对话的 HTTP 建连、SSE 解析、轮次续写与兜底结果（L-012 从 AiClient 外提）。 */
final class AiStreamIo {

    private AiStreamIo() { }

    static AiClient.ChatResult postChatHttp(AppSettings settings, String endpoint, JSONObject body)
            throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(connection);
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings != null ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings != null ? settings.readTimeout : 120000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream output = connection.getOutputStream();
            output.write(payload);
            output.flush();
            output.close();

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(responseText)));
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
            String content = AiClient.safeOptString(message, "content").trim();
            String reasoning = AiClient.safeOptString(message, "reasoning_content").trim();
            if (reasoning.isEmpty()) {
                reasoning = AiClient.safeOptString(message, "reasoning").trim();
            }
            if (content.isEmpty()) {
                throw new RuntimeException(AiResponseErrors.emptyReply());
            }
            return new AiClient.ChatResult(content, reasoning);
        } finally {
            clearActiveConn(connection);
            connection.disconnect();
        }
    }

    public static void registerActiveConn(Object token, HttpURLConnection conn) {
        if (token == null || conn == null) return;
        synchronized (AiClient.ACTIVE_CONNS) {
            java.util.Set<HttpURLConnection> set = AiClient.ACTIVE_CONNS.get(token);
            if (set == null) {
                set = java.util.Collections.newSetFromMap(
                        new java.util.IdentityHashMap<HttpURLConnection, Boolean>());
                AiClient.ACTIVE_CONNS.put(token, set);
            }
            set.add(conn);
        }
    }
    public static void registerActiveConn(HttpURLConnection conn) {
        registerActiveConn(AiClient.GEN_TOKEN.get(), conn);
    }

    public static void clearActiveConn(Object token, HttpURLConnection conn) {
        if (token == null || conn == null) return;
        synchronized (AiClient.ACTIVE_CONNS) {
            java.util.Set<HttpURLConnection> set = AiClient.ACTIVE_CONNS.get(token);
            if (set != null) {
                set.remove(conn);
                if (set.isEmpty()) AiClient.ACTIVE_CONNS.remove(token);
            }
        }
    }
    public static void clearActiveConn(HttpURLConnection conn) {
        clearActiveConn(AiClient.GEN_TOKEN.get(), conn);
    }

    static boolean startContinuation(String content, boolean roundCut, boolean producedNew,
            int[] continueRounds, int maxContinues, StringBuilder carry, JSONArray messages,
            String[] finishReason, boolean[] sawDone, AiClient.StreamListener listener) throws Exception {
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

    static boolean nudgeReplyIfNeeded(String content, String toolLog, boolean sendTools,
            boolean hasHandler, boolean toolsEmpty, int[] nudgedThisTurn, StringBuilder contentAll,
            JSONArray messages, AiClient.StreamListener listener) throws Exception {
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

    static void applyNoContentFallback(AppSettings settings, String systemPrompt, String userText,
            String toolLog, StringBuilder contentAll, JSONArray tools, AiClient.ToolHandler handler,
            java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        if (contentAll.toString().trim().isEmpty()
                && tools != null && tools.length() > 0 && handler != null
                && (stopFlag == null || !stopFlag.get())) {
            String forced = concludeWithoutTools(settings, systemPrompt, userText, toolLog);
            if (!forced.isEmpty()) contentAll.append(forced);
        }
    }

    static void appendStoppedContent(StringBuilder contentAll, AiClient.StreamTurn turn) {
        if (turn.content.length() > 0) {
            if (contentAll.length() > 0) contentAll.append("\n\n");
            contentAll.append(turn.content);
        }
    }

    static String appendStreamReasoning(StringBuilder reasoningAll, String reasoning,
            String lastReasoning, ReasoningNegotiator.Style floatStyle, int floatValueIndex,
            AppSettings settings, AiClient.StreamListener listener) {
        if (!reasoning.isEmpty()) {
            lastReasoning = reasoning;

            if (floatStyle != null) {
                ReasoningNegotiator.rememberSuccess(AiClient.chatBase(settings), AiClient.chatModel(settings),
                        floatStyle, floatValueIndex);
            }

            if (reasoningAll.length() > 0) reasoningAll.append("\n\n");
            reasoningAll.append(reasoning);

            if (listener != null) listener.onReasoningDelta("\n\n");
        }
        return lastReasoning;
    }

    static String mergeCarriedContent(StringBuilder carry, StringBuilder contentBuf,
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

    static void addContinueMessages(JSONArray messages, String content) throws Exception {
        messages.put(new JSONObject().put("role", "assistant").put("content", content));
        messages.put(new JSONObject().put("role", "user").put("content",
                "Your previous reply broke off at “" + ReplyGuard.tailForPrompt(content) + "” — that was not you finishing; "
                        + "the upstream/network cut this output short.\n"
                        + "If that passage was in fact already a complete reply, **reply with just the single token " + ReplyGuard.CONTINUE_DONE
                        + "** and nothing else.\n"
                        + "Otherwise keep writing from exactly where it broke off: do not repeat what you already wrote, do not start over, "
                        + "do not explain or apologize — just pick up mid-sentence with the very next words."));
    }

    static void addNudgeMessages(JSONArray messages, ReplyNudge.Kind nudge, String content) throws Exception {
        messages.put(new JSONObject().put("role", "assistant")
                .put("content", ReplyNudge.assistantContent(nudge, content)));
        messages.put(new JSONObject().put("role", "user")
                .put("content", ReplyNudge.followUpPrompt(nudge, content)));
    }

    static String resolveFullReasoning(StringBuilder reasoningAll, String reasoning,
            String lastReasoning) {
        String fullReasoning = reasoningAll.length() > 0 ? reasoningAll.toString()
                : (reasoning.isEmpty() ? lastReasoning : reasoning);
        return fullReasoning;
    }

    static AiClient.ChatResult buildChatStreamResult(String full, String fullReasoning, String toolLog,
            int accPrompt, int[] lastPromptTok, int accCompletion, String[] finishReason,
            int[] continueRounds, boolean roundCut, int maxContinues) {
        AiClient.ChatResult r = new AiClient.ChatResult(full, fullReasoning);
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

    static AiClient.ChatResult buildChatStreamFallback(StringBuilder contentAll, StringBuilder reasoningAll,
            String lastReasoning, String toolLog, int accPrompt, int[] lastPromptTok,
            int accCompletion, int[] continueRounds) {
        AiClient.ChatResult fallback = new AiClient.ChatResult(contentAll.toString().trim(),
                reasoningAll.length() > 0 ? reasoningAll.toString() : lastReasoning);
        fallback.toolLog = toolLog;
        fallback.promptTokens = accPrompt;
        fallback.contextTokens = lastPromptTok[0];
        fallback.completionTokens = accCompletion;
        fallback.totalTokens = accPrompt + accCompletion;
        fallback.continueRounds = continueRounds[0];
        return fallback;
    }

    static String concludeWithoutTools(AppSettings settings, String systemPrompt,
            String userText, String toolLog) {
        try {
            String digest = toolLog == null ? "" : toolLog.trim();
            android.util.Log.w("VC_AGENT", UpstreamCompatText.noContentFallback());
            String ask = "[Tool rounds are used up - write the conclusion now, call no tool]\n\n"
                    + "[Data already gathered]\n" + (digest.isEmpty() ? "(nothing)" : digest)
                    + "\n\n[Original request]\n" + (userText == null ? "" : userText);
            AiClient.ChatResult forced = AiClient.chatDirect(AiClient.chatBase(settings), AiClient.chatKey(settings), AiClient.chatModel(settings),
                    systemPrompt, null, ask, null, 2, null, AiClient.thinkingLevelOf(settings));
            if (forced != null && forced.content != null && !forced.content.trim().isEmpty()) {
                return forced.content.trim();
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_AGENT", UpstreamCompatText.retryWithoutToolsFailed(t.getMessage()));
        }
        return "";
    }

    static void configureStreamPost(HttpURLConnection conn, AppSettings settings, JSONObject body)
            throws Exception {
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(AiClient.connTimeoutMs(settings, 20000));
        conn.setReadTimeout(AiClient.readTimeoutMs(settings, 120000));
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "text/event-stream");
        conn.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());
        OutputStream output = conn.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    static AiClient.StreamTurn streamTurn(AppSettings settings, String endpoint, JSONObject body,
            AiClient.StreamListener listener, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
            int iter, boolean sendTools) throws Exception {
        AiClient.StreamTurn turn = new AiClient.StreamTurn();
        AiClient.StreamState st = new AiClient.StreamState();
        final StringBuilder contentBuf = st.contentBuf;
        final StringBuilder reasoningBuf = st.reasoningBuf;
        final String[] finishReason = st.finishReason;
        final boolean[] sawDone = st.sawDone;
        final boolean[] sawFinish = st.sawFinish;
        final long sseStartAt = st.sseStartAt;
        final int[] cdCount = st.cdCount, cdMaxLen = st.cdMaxLen;
        final long[] cdFirstAt = st.cdFirstAt, cdLastAt = st.cdLastAt;
        final int[] rdCount = st.rdCount;
        AiClient.StreamUsage usage = new AiClient.StreamUsage();

        android.util.Log.i("VC_SDIAG", StreamDiagText.iterationStart(iter, body.optString("model"),
                body.opt("max_tokens"), sendTools));

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(stopFlag, connection);
        try {
            configureStreamPost(connection, settings, body);
            int code = connection.getResponseCode();
            if (code >= 400) {
                String err = AiClient.readAll(connection.getErrorStream());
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

    static void handleStreamFailure(Exception e, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                            AiClient.StreamTurn turn, StringBuilder contentBuf) throws Exception {
        if (stopFlag != null && stopFlag.get()) {
            turn.stopped = true;
        } else {
            boolean stalledMidStream = contentBuf.length() > 0
                    && (e instanceof java.io.IOException);
            if (!stalledMidStream) throw e;
            android.util.Log.w("VC_STREAM", StreamDiagText.streamBroke(e.getClass().getSimpleName(),
                    AiClient.safeSnippet(String.valueOf(e.getMessage())), contentBuf.length()));
        }
    }

    static void fillTurnFromState(AiClient.StreamTurn turn, StringBuilder contentBuf, StringBuilder reasoningBuf,
                                          String[] finishReason, boolean[] sawDone, boolean[] sawFinish,
                                          AiClient.StreamUsage usage) {
        turn.content = contentBuf.toString();
        turn.reasoning = reasoningBuf.toString();
        turn.finishReason = finishReason[0];
        turn.sawDone = sawDone[0];
        turn.sawFinish = sawFinish[0];
        turn.sawUsage = usage.sawUsage;
        turn.prompt = usage.prompt;
        turn.completion = usage.completion;
    }

    static AiClient.StreamUsage readStreamResponse(HttpURLConnection connection, AiClient.StreamState st,
            ToolCallAssembler tools, AiClient.StreamListener listener,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        AiClient.StreamUsage usage = new AiClient.StreamUsage();
        pumpStreamChunks(reader, st, tools, listener, stopFlag, usage);
        return usage;
    }

    static void pumpStreamChunks(java.io.BufferedReader reader, AiClient.StreamState st, ToolCallAssembler tools,
            AiClient.StreamListener listener, final java.util.concurrent.atomic.AtomicBoolean stopFlag,
            AiClient.StreamUsage usage) throws Exception {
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

    static HttpURLConnection resolveStreamError(String err, int code, AppSettings settings,
            String endpoint, JSONObject body, HttpURLConnection connection,
            final java.util.concurrent.atomic.AtomicBoolean stopFlag, int iter, boolean sendTools)
            throws Exception {
        if (code == 400 && !HttpErrorRules.isRateLimited(code, err)) {
            android.util.Log.w("VC_USAGE", UpstreamCompatText.streamOptionsRejected(AiClient.safeSnippet(err)));
            body.remove("stream_options");

            HttpURLConnection retry = (HttpURLConnection) new URL(endpoint).openConnection();
            registerActiveConn(stopFlag, retry);
            configureStreamPost(retry, settings, body);
            code = retry.getResponseCode();
            if (code >= 400) {
                String err2 = AiClient.readAll(retry.getErrorStream());
                clearActiveConn(stopFlag, retry);
                retry.disconnect();
                if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, err2)) {
                    throw new AiClient.ToolsUnsupportedException("HTTP " + code + " " + AiClient.safeSnippet(err2));
                }
                throw new RuntimeException("HTTP " + code + " " + AiClient.safeSnippet(err2));
            }
            clearActiveConn(stopFlag, connection);
            connection.disconnect();
            return retry;
        }
        if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, err)) {
            throw new AiClient.ToolsUnsupportedException("HTTP " + code + " " + AiClient.safeSnippet(err));
        } else {
            throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(err)));
        }
    }

    static void parseStreamChunk(JSONObject chunk, AiClient.StreamState st, ToolCallAssembler tools,
            AiClient.StreamListener listener) throws org.json.JSONException {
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

        String rd = AiClient.safeOptString(delta, "reasoning_content");
        if (rd.isEmpty()) rd = AiClient.safeOptString(delta, "reasoning");
        if (!rd.isEmpty()) {
            reasoningBuf.append(rd);
            ++rdCount[0];
            if (listener != null) listener.onReasoningDelta(rd);
        }

        String cd = AiClient.safeOptString(delta, "content");
        if (!cd.isEmpty()) {
            contentBuf.append(cd);
            ++cdCount[0];
            if (cd.length() > cdMaxLen[0]) cdMaxLen[0] = cd.length();
            long nowMs = System.currentTimeMillis();
            if (cdFirstAt[0] < 0) {
                cdFirstAt[0] = nowMs;
                android.util.Log.i("VC_SDIAG", StreamDiagText.firstContent(
                        nowMs - sseStartAt, cd.length(), AiClient.safeSnippet(cd)));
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

    static void logStreamDiag(AiClient.StreamState st, int iter, StringBuilder contentBuf) {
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

    static JSONObject postChatForMessage(AppSettings settings, String endpoint,
            JSONObject body, int iter, boolean sendTools) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        registerActiveConn(connection);
        String responseText;
        int code;
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(AiClient.connTimeoutMs(settings, 20000));
            connection.setReadTimeout(AiClient.readTimeoutMs(settings, 120000));
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());
            OutputStream output = connection.getOutputStream();
            output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();
            code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            responseText = AiClient.readAll(input);
        } finally {
            clearActiveConn(connection);
            connection.disconnect();
        }
        if (code >= 400) {

            if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, responseText)) {
                throw new AiClient.ToolsUnsupportedException("HTTP " + code + " " + AiClient.safeSnippet(responseText));
            }
            throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(responseText)));
        }
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new RuntimeException(AiResponseErrors.missingChoices());
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) throw new RuntimeException(AiResponseErrors.missingMessage());
        return message;
    }

    static int nudgeAnnouncement(JSONArray messages, StringBuilder contentAll,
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

    static AiClient.ChatResult buildChatResult(String content, StringBuilder contentAll,
            String reasoning, String lastReasoning, String toolLog) {
        String full = AiClient.sanitizeFullContent(contentAll, content, toolLog);
        AiClient.ChatResult r = new AiClient.ChatResult(full, reasoning.isEmpty() ? lastReasoning : reasoning);
        r.toolLog = toolLog;
        return r;
    }

    static AiClient.ChatResult buildChatFallback(StringBuilder contentAll, String lastReasoning,
            String toolLog) {
        AiClient.ChatResult fallback = new AiClient.ChatResult(contentAll.toString().trim(), lastReasoning);
        fallback.toolLog = toolLog;
        return fallback;
    }

}
