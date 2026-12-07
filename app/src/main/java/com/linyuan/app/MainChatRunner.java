package com.linyuan.app;

import android.content.Context;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AiErrorText;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.AssistantReplyStored;
import com.linyuan.app.core.ChatRunText;
import com.linyuan.app.core.DurationMarker;
import com.linyuan.app.core.InterruptedReplyContext;
import com.linyuan.app.core.StreamRunText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.MemoryExtractor;
import com.linyuan.app.groupchat.ChatNotifier;
import com.linyuan.app.voice.WorkSound;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 主对话的一轮编排（V3-030 从 MainActivity 外提，判定与文案一行未改）：
 * 实时回调 → 三级降级请求 → 成功/暂停/失败收尾 → 落库/提醒/朗读。
 * 生成状态、记忆注入、实时气泡与界面刷新都经 {@link Host} 注入。
 */
final class MainChatRunner {

    interface Host {
        Context context();

        AppSettings settings();

        AppDatabase db();

        long currentConversationId();

        void setGeneratingConversationId(long id);

        long generatingConversationId();

        boolean isGenerating();

        void setGenerating(boolean value);

        AtomicBoolean generatingStop();

        void setGeneratingStop(AtomicBoolean stop);

        void acquireChatWakeLock();

        void releaseChatWakeLock();

        void updateSendButtonMode();

        boolean callActive();

        void setCallLoading(boolean on);

        void renderAllMessages();

        void setStatusText(String text);

        void setLiveTranscript(String text);

        void rememberContextTokens(int tokens);

        void showLiveProcess();

        void setLiveStatus(String text);

        void appendLiveReasoning(String delta);

        void appendLiveContent(String delta);

        void appendLiveTool(String name, String summary, boolean start);

        void discardLiveRound(String reason);

        void runInBackground(Runnable task);

        void runOnUi(Runnable task);

        void toast(String message);

        List<AppDatabase.MessageItem> contextSlice(long anchor);

        String inputModeHint();

        String interruptedReplyText();

        float interruptedPlayedRatio();

        void clearInterruptedReply();

        String buildSystemPromptWithMemory(String queryText);

        List<String> loadMemoryContents(String queryText);

        org.json.JSONArray buildAllTools();

        String handleAllTool(String name, org.json.JSONObject args) throws Exception;

        int maxToolIterations();

        boolean mainChatUsesTools();

        boolean needsMemoryExtraction(String userText, String reply);

        void saveExtractedMemories(String userText, String reply);

        String lastToolLog();

        void setLastToolLog(String toolLog);

        int lastTotalTokens();

        void setLastTotalTokens(int tokens);

        List<Long> lastInjectedMemoryIds();

        String lastGenImageModel();

        void setLastGenImageModel(String model);

        List<String> takeGeneratedImages();

        void maybeAutoDistill();

        String buildSearchBackfill(String reply);

        void clearSearchSessionResults();

        void loadMemoryUi();

        void flushLiveBubble();

        void removeLiveProcess();

        void removeProgressBubble();

        void pushIslandDone();

        boolean finishStreamingSpeech();

        void synthesizeAndPlay(long id, String reply);
    }

    private final Host host;

    MainChatRunner(Host host) {
        this.host = host;
    }

    /** 主对话/文档流的统一实时回调；logTool=true 时额外打点工具起止（排查用）。 */
    AiClient.StreamListener liveStreamListener(final boolean logTool) {
        return new AiClient.StreamListener() {
            @Override public void onReasoningDelta(String delta) { host.appendLiveReasoning(delta); }
            @Override public void onContentDelta(String delta) { host.appendLiveContent(delta); }
            @Override public void onToolStart(String name, String argSummary) {
                if (logTool) {
                    android.util.Log.i("VC_LIVE", "toolStart " + name);
                }
                host.appendLiveTool(name, argSummary, true);
            }
            @Override public void onToolEnd(String name, String resultSummary) {
                if (logTool) {
                    android.util.Log.i("VC_LIVE", "toolEnd " + name);
                }
                host.appendLiveTool(name, resultSummary, false);
            }
            @Override public void onRoundDiscarded(String reason) { host.discardLiveRound(reason); }
            @Override public void onContinue(String note) { host.setLiveStatus("⏳ " + note); }
        };
    }

    void handleUserText(String text) {
        if (text.trim().isEmpty()) {
            return;
        }
        if (host.isGenerating()) {
            host.toast(ChatRunText.busyGenerating());
            return;
        }

        final long textConvId = host.currentConversationId();
        host.setGeneratingConversationId(textConvId);
        final long userMsgId = host.db().insertMessage("user", text.trim(), null, null, 0, textConvId);
        enterGeneratingState();

        final String interruptedCtx = host.interruptedReplyText();
        final float interruptedRatio = host.interruptedPlayedRatio();
        host.clearInterruptedReply();

        host.showLiveProcess();
        host.setLiveStatus(ChatRunText.liveLoadingContext());

        final String cleanUserText = DurationMarker.strip(text).trim();
        final String userText = cleanUserText;

        final String modePrefix = host.inputModeHint();
        final String modelText = modePrefix + "\n" + cleanUserText;
        final AtomicBoolean stopToken = host.generatingStop();
        host.runInBackground(() -> runUserTurn(userMsgId, interruptedCtx, interruptedRatio, userText, modelText, stopToken));
    }

    /** 界面切到「生成中」：刷新列表、状态条、录音转写、发送按钮，并占住唤醒锁。 */
    private void enterGeneratingState() {
        host.renderAllMessages();
        host.setStatusText(ChatRunText.thinking());
        host.setLiveTranscript("");
        host.setGenerating(true);
        host.acquireChatWakeLock();
        host.setGeneratingStop(new AtomicBoolean(false));
        host.updateSendButtonMode();

        if (host.callActive()) {
            host.setCallLoading(true);
        }
    }

    /** 后台跑这一轮：带上中断上下文建上下文 → 走请求梯子 → 成功/暂停/失败三条路都回到 afterAiReply。 */
    private void runUserTurn(long userMsgId, String interruptedCtx, float interruptedRatio,
                             String userText, String modelText,
                             AtomicBoolean stopToken) {
        AiClient.bindGenerationToken(stopToken);
        try {
            List<AppDatabase.MessageItem> recent = host.contextSlice(userMsgId);
            String interruptedNote = InterruptedReplyContext.build(interruptedCtx, interruptedRatio);
            if (interruptedNote != null) {
                recent.add(new AppDatabase.MessageItem(-1, "assistant",
                        interruptedNote, null, System.currentTimeMillis()));
            }

            host.setLiveStatus(ChatRunText.liveGenerating());
            AiClient.resetLiveToolLog();
            ChatOutcome outcome = runChatLadder(userText, modelText, recent, stopToken);
            if (outcome.paused) {
                host.runOnUi(() -> afterAiReply("", "", userText, null));
                return;
            }
            AiClient.ChatResult result = outcome.result;

            final AiClient.ChatResult fr = result;
            host.setLastToolLog(fr.toolLog == null ? "" : fr.toolLog);
            host.setLastTotalTokens(fr.totalTokens);
            host.rememberContextTokens(fr.contextTokens);
            final String frText = (fr.content == null || fr.content.trim().isEmpty())
                    && AiClient.isAborted(stopToken)
                    ? ChatRunText.livePausedNoContent() : fr.content;
            host.runOnUi(() -> afterAiReply(frText, fr.reasoning, userText, null));
        } catch (Exception e) {
            if (AiClient.isAborted(stopToken)) {
                android.util.Log.i("VC_STREAM", StreamRunText.pausedDiscard());
                host.runOnUi(() -> afterAiReply(ChatRunText.livePausedNoContent(), "", userText, null));
                return;
            }

            String err = describeAiError(e);
            android.util.Log.e("VC_STREAM", StreamRunText.requestFailed(err), e);
            host.setLiveStatus(ChatRunText.liveRequestFailed(err));
            AiClient.ChatResult fallback = new AiClient.ChatResult(MemoryExtractor.mockReply(userText, new ArrayList<>()), "");
            // 请求断了但操作已经做过：取回来记进历史，别让用户白等一场。
            // （用户主动暂停走的是上面那条分支，不会走到这里。）
            fallback.toolLog = AiClient.takeLiveToolLog();
            host.runOnUi(() -> afterAiReply(fallback.content, fallback.reasoning, userText, err));
        } finally {
            AiClient.clearGenerationToken();
        }
    }

    /** 一次对话的结果，外加「限流等待期间用户按了暂停」这一提前退出信号。 */
    private static final class ChatOutcome {
        final AiClient.ChatResult result;
        final boolean paused;

        ChatOutcome(AiClient.ChatResult result, boolean paused) {
            this.result = result;
            this.paused = paused;
        }
    }

    /**
     * 主对话的三级降级：流式带工具 → 限流后重试一次流式 → 完整回复（非流式带工具）。
     * 工具被端点拒绝时直接退到不带工具的流式。任一级成功都会顺带做记忆抽取。
     */
    private ChatOutcome runChatLadder(String userText, String modelText,
            List<AppDatabase.MessageItem> recent,
            final AtomicBoolean stopToken) throws Exception {
        final int maxIters = host.maxToolIterations();
        if (!host.mainChatUsesTools()) {
            AiClient.ChatResult r = AiClient.chat(host.settings(), modelText, host.loadMemoryContents(userText), recent);
            host.saveExtractedMemories(userText, r.content);
            return new ChatOutcome(r, false);
        }

        String systemPrompt = host.buildSystemPromptWithMemory(userText);
        try {
            AiClient.ChatResult r = AiClient.chatWithToolsStream(host.settings(), systemPrompt, recent, modelText,
                    host.buildAllTools(), host::handleAllTool, maxIters,
                    liveStreamListener(true), stopToken);
            if (host.needsMemoryExtraction(userText, r.content)) {
                host.saveExtractedMemories(userText, r.content);
            }
            return new ChatOutcome(r, false);
        } catch (AiClient.ToolsUnsupportedException te) {
            AiClient.ChatResult r = AiClient.chat(host.settings(), modelText, host.loadMemoryContents(userText), recent);
            host.saveExtractedMemories(userText, r.content);
            return new ChatOutcome(r, false);
        } catch (Exception se) {
            String em = se.getMessage() == null ? "" : se.getMessage();
            if (!AiErrorText.isRateLimited(em)) {
                android.util.Log.w("VC_STREAM", "stream failed, fallback to non-stream: " + em);
                host.setLiveStatus(ChatRunText.liveStreamFallback());
                return new ChatOutcome(chatWithToolsFull(userText, modelText, systemPrompt, recent, maxIters), false);
            }

            host.setLiveStatus(ChatRunText.liveRateLimitedRetry());
            android.util.Log.w("VC_STREAM", StreamRunText.rateLimitedRetry(em));
            try {
                Thread.sleep(3000L);
            } catch (InterruptedException ignored) {
                // 限流等待被打断也走下一档
            }

            if (stopToken != null && stopToken.get()) {
                android.util.Log.i("VC_STREAM", StreamRunText.pausedDuringRateLimit());
                return new ChatOutcome(null, true);
            }
            try {
                AiClient.ChatResult r = AiClient.chatWithToolsStream(host.settings(), systemPrompt, recent, modelText,
                        host.buildAllTools(), host::handleAllTool, maxIters,
                        liveStreamListener(false), stopToken);
                if (host.needsMemoryExtraction(userText, r.content)) {
                    host.saveExtractedMemories(userText, r.content);
                }
                return new ChatOutcome(r, false);
            } catch (Exception se2) {
                host.setLiveStatus(ChatRunText.liveRateLimitedFallback());
                android.util.Log.w("VC_STREAM", StreamRunText.retryDowngraded(se2.getMessage()));
                return new ChatOutcome(chatWithToolsFull(userText, modelText, systemPrompt, recent, maxIters), false);
            }
        }
    }

    /** 非流式带工具的最后一档；成功后顺带做记忆抽取。 */
    private AiClient.ChatResult chatWithToolsFull(String userText, String modelText,
            String systemPrompt, List<AppDatabase.MessageItem> recent, int maxIters) throws Exception {
        AiClient.ChatResult r = AiClient.chatWithTools(host.settings(), systemPrompt, recent, modelText,
                host.buildAllTools(), host::handleAllTool, maxIters);
        if (host.needsMemoryExtraction(userText, r.content)) {
            host.saveExtractedMemories(userText, r.content);
        }
        return r;
    }

    private static String describeAiError(Exception e) {
        return AiErrorText.describe(e);
    }

    void afterAiReply(String reply, String reasoning, String userText, String failure) {
        finishReplyUi();

        notifyReplyIfReady(reply, failure);

        host.setCallLoading(false);

        if (reply == null || reply.trim().isEmpty()) {
            reply = AssistantReplyStored.emptyReplyFallback(
                    host.lastToolLog() != null && !host.lastToolLog().trim().isEmpty());
        }

        List<String> genImgs = host.takeGeneratedImages();

        String stored = AssistantReplyStored.build(
                reply, failure, host.lastInjectedMemoryIds(),
                reasoning, host.settings().enableThinking,
                host.lastToolLog(), genImgs, host.lastGenImageModel());

        long id = storeAssistantReply(stored, reply);

        if (failure != null) {
            host.toast(AiErrorText.localDemoFallback(failure));
        }

        playbackAfterReply(id, reply);
    }

    /** 收尾生成态：放掉唤醒锁、清掉「正在生成」的所有界面痕迹，再播完成音。 */
    private void finishReplyUi() {
        if (!host.callActive()) {
            host.releaseChatWakeLock();
        }

        host.setGeneratingStop(null);
        host.setGenerating(false);
        host.updateSendButtonMode();

        try {
            host.flushLiveBubble();
        } catch (Exception ignored) {
            // 实时气泡可能已经拆掉
        }
        host.removeLiveProcess();
        host.removeProgressBubble();
        host.pushIslandDone();
        host.setGenerating(false);

        try {
            WorkSound.play(host.context(), WorkSound.EV_DONE, true);
        } catch (Exception ignored) {
            // 完成音失败不影响回复落库
        }
    }

    /** 单聊回复提醒：只在「真回复、没失败」时响。 */
    private void notifyReplyIfReady(String reply, String failure) {
        if (failure == null && reply != null && !reply.trim().isEmpty()) {
            try {
                if (ChatNotifier.isEnabled(host.context(), false)) {
                    ChatNotifier.playAlertInApp(host.context(), false);
                }

                ChatNotifier.notifyChatReply(host.context(), reply);
            } catch (Exception e) {
                android.util.Log.w("VC_NOTIFY",
                        com.linyuan.app.core.IslandLogText.notifyFailed(e.getMessage()));
            }
        }
    }

    /** 落库 + 记忆计数 + 自动蒸馏 + 搜索补写 + 刷新界面，返回新消息 id。 */
    private long storeAssistantReply(String stored, String reply) {
        if (!host.lastInjectedMemoryIds().isEmpty()) {
            for (Long mid : host.lastInjectedMemoryIds()) {
                try {
                    host.db().touchMemory(mid);
                } catch (Exception ignored) {
                    // 记忆可能已被删除
                }
            }
            host.lastInjectedMemoryIds().clear();
        }
        host.setLastToolLog("");
        host.setLastGenImageModel("");

        long id = host.db().insertMessage("assistant", stored, null,
                host.settings() == null ? null : host.settings().chatModel, host.lastTotalTokens(),
                host.generatingConversationId());
        host.setLastTotalTokens(0);

        host.maybeAutoDistill();

        String backfill = host.buildSearchBackfill(reply);
        if (backfill != null) {
            host.db().insertMessage("assistant", backfill, null, null, 0, host.generatingConversationId());
        }
        host.clearSearchSessionResults();
        host.loadMemoryUi();
        host.renderAllMessages();
        return id;
    }

    /** 通话中就念出来（流式播报优先），否则只提示「点播放可听语音」。 */
    private void playbackAfterReply(long id, String reply) {
        host.setStatusText(ChatRunText.replyDonePlayback());
        if (host.callActive()) {
            if (host.finishStreamingSpeech()) {
                host.setStatusText(ChatRunText.speaking());
            } else {
                host.setStatusText(ChatRunText.readingReply());
                host.synthesizeAndPlay(id, reply);
            }
        }
    }
}