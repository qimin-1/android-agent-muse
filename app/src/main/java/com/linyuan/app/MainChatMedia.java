package com.linyuan.app;

import android.content.Context;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ChatRunText;
import com.linyuan.app.core.ImportStatusText;
import com.linyuan.app.core.StreamRunText;
import com.linyuan.app.core.VisionUserPrompt;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.ImageStore;
import com.linyuan.app.data.MemoryExtractor;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 带文档 / 带图片的一轮对话（V3-030 从 MainActivity 外提，判定与文案一行未改）。
 * 生成状态、实时气泡、记忆注入与界面复位都经 {@link Host} 注入。
 */
final class MainChatMedia {

    interface Host {
        Context context();

        AppSettings settings();

        AppDatabase db();

        long currentConversationId();

        boolean isGenerating();

        void setGenerating(boolean value);

        void setGeneratingConversationId(long id);

        AtomicBoolean generatingStop();

        void setGeneratingStop(AtomicBoolean stop);

        void acquireChatWakeLock();

        void updateSendButtonMode();

        boolean callActive();

        void setCallLoading(boolean on);

        void showLiveProcess();

        void setLiveStatus(String text);

        void runInBackground(Runnable task);

        void runOnUi(Runnable task);

        void toast(String message);

        void setStatusText(String text);

        void setLiveTranscript(String text);

        void renderAllMessages();

        List<AppDatabase.MessageItem> contextSlice(long anchor);

        String inputModeHint();

        String trimToBudget(String text, int budget);

        String buildSystemPromptWithMemory(String queryText);

        List<String> loadMemoryContents(String queryText);

        JSONArray buildAllTools();

        String handleAllTool(String name, JSONObject args) throws Exception;

        int maxToolIterations();

        boolean mainChatUsesTools();

        void appendLiveReasoning(String delta);

        void appendLiveContent(String delta);

        void appendLiveTool(String name, String summary, boolean start);

        void discardLiveRound(String reason);

        void rememberContextTokens(int tokens);

        void setLastToolLog(String toolLog);

        void setLastTotalTokens(int tokens);

        void afterAiReply(String content, String reasoning, String userText, String error);

        void removeLiveProcess();

        void removeProgressBubble();

        boolean needsMemoryExtraction(String userText, String reply);

        void saveExtractedMemories(String userText, String reply);
    }

    private final Host host;

    MainChatMedia(Host host) {
        this.host = host;
    }

    // ------------------------------------------------------------
    // 文档
    // ------------------------------------------------------------

    void handleUserTextWithDoc(String prompt, String docContent, boolean truncated) {
        if (host.isGenerating()) {
            host.toast(ChatRunText.busyGenerating());
            return;
        }
        host.setGenerating(true);
        host.acquireChatWakeLock();
        host.setGeneratingStop(new AtomicBoolean(false));
        host.updateSendButtonMode();
        final String userText = prompt;

        final DocTurn turn = buildDocTurn(prompt, docContent);

        if (host.callActive()) {
            host.setCallLoading(true);
        }

        host.showLiveProcess();
        host.setLiveStatus(ChatRunText.liveAnalyzingDocument());
        host.runInBackground(() -> {
            try {
                List<AppDatabase.MessageItem> recent = host.contextSlice(turn.msgAnchor);
                host.setLiveStatus(ChatRunText.liveGenerating());
                AiClient.resetLiveToolLog();
                AiClient.ChatResult result = runDocChat(recent, turn, userText);

                final AiClient.ChatResult fr = result;
                host.setLastToolLog(fr.toolLog == null ? "" : fr.toolLog);
                host.setLastTotalTokens(fr.totalTokens);
                host.rememberContextTokens(fr.contextTokens);
                host.runOnUi(() -> host.afterAiReply(fr.content, fr.reasoning, userText, null));
            } catch (Exception e) {
                handleDocChatFailure(e, userText);
            }
        });
    }

    /** 带文档一轮的文本准备：模型文本、历史锚点、预算裁剪后的用户正文。 */
    static final class DocTurn {
        final String modelText;
        final long msgAnchor;
        final String fullUser;

        DocTurn(String modelText, long msgAnchor, String fullUser) {
            this.modelText = modelText;
            this.msgAnchor = msgAnchor;
            this.fullUser = fullUser;
        }
    }

    /** 按 token 预算裁剪文档，拼出这一轮真正发出去的正文。 */
    private DocTurn buildDocTurn(String prompt, String docContent) {
        final String modelText = host.inputModeHint() + prompt;
        final long msgAnchor = host.db().getMaxMessageId();
        final String modeHint = host.inputModeHint();

        final String docTrim = host.trimToBudget(docContent,
                host.settings().shortTermBudgetTokens > 0 ? host.settings().shortTermBudgetTokens : 300000);
        final String fullUser = modeHint + prompt + ImportStatusText.uploadedDocBlock(docTrim);
        return new DocTurn(modelText, msgAnchor, fullUser);
    }

    /** 带文档这一轮的模型请求：优先带工具流式，不支持工具/流式失败时逐级降级。 */
    private AiClient.ChatResult runDocChat(List<AppDatabase.MessageItem> recent, DocTurn turn,
                                           String userText) throws Exception {
        AiClient.ChatResult result;
        if (host.mainChatUsesTools()) {
            String systemPrompt = host.buildSystemPromptWithMemory(userText);
            try {
                result = AiClient.chatWithToolsStream(host.settings(), systemPrompt, recent, turn.fullUser,
                        host.buildAllTools(), host::handleAllTool,
                        host.maxToolIterations(),
                        new AiClient.StreamListener() {
                            @Override public void onReasoningDelta(String delta) { host.appendLiveReasoning(delta); }
                            @Override public void onContentDelta(String delta) { host.appendLiveContent(delta); }
                            @Override public void onToolStart(String name, String argSummary) { host.appendLiveTool(name, argSummary, true); }
                            @Override public void onToolEnd(String name, String resultSummary) { host.appendLiveTool(name, resultSummary, false); }
                            @Override public void onRoundDiscarded(String reason) { host.discardLiveRound(reason); }
                            @Override public void onContinue(String note) { host.setLiveStatus("⏳ " + note); }
                        }, host.generatingStop());
            } catch (AiClient.ToolsUnsupportedException te) {
                result = AiClient.chat(host.settings(), turn.modelText, host.loadMemoryContents(userText), recent);
            } catch (Exception se) {
                android.util.Log.w("VC_STREAM", "doc stream failed, fallback: " + se.getMessage());
                result = AiClient.chatWithTools(host.settings(), systemPrompt, recent, turn.fullUser,
                        host.buildAllTools(), host::handleAllTool, host.maxToolIterations());
            }
        } else {
            result = AiClient.chat(host.settings(), turn.modelText, host.loadMemoryContents(userText), recent);
        }
        return result;
    }

    /** 带文档这一轮彻底失败：状态栏如实报错、取回已执行工具日志、插入本地兜底并落库。 */
    private void handleDocChatFailure(Exception e, String userText) {
        String err = describeAiError(e);
        android.util.Log.e("VC_STREAM", StreamRunText.requestFailed(err), e);
        host.setLiveStatus(ChatRunText.liveRequestFailed(err));
        AiClient.ChatResult fallback = new AiClient.ChatResult(MemoryExtractor.mockReply(userText, new ArrayList<>()), "");
        // 请求虽然断了，但已经做完的操作不能丢：取回来一起落进历史，
        // 下次让它继续时它知道自己做到哪了（不注入"请继续"之类的指令）。
        fallback.toolLog = AiClient.takeLiveToolLog();
        host.runOnUi(() -> host.afterAiReply(fallback.content, fallback.reasoning, userText, err));
    }

    private static String describeAiError(Exception e) {
        return com.linyuan.app.core.AiErrorText.describe(e);
    }

    // ------------------------------------------------------------
    // 图片
    // ------------------------------------------------------------

    void handleUserTextWithImage(String text, String imageB64) {
        if (host.isGenerating()) {
            host.toast(ChatRunText.busyGenerating());
            return;
        }
        String userContent = VisionUserPrompt.questionOr(text);

        String imgPath = ImageStore.save(host.context(), imageB64);
        String storedContent = VisionUserPrompt.storedContent(userContent, imgPath);

        final long imgConvId = host.currentConversationId();
        host.setGeneratingConversationId(imgConvId);
        final long userMsgId = host.db().insertMessage("user", storedContent, null, null, 0, imgConvId);
        host.renderAllMessages();
        host.setStatusText(ChatRunText.recognizingImage());
        host.setLiveTranscript("");
        host.setGenerating(true);
        host.acquireChatWakeLock();
        host.setGeneratingStop(new AtomicBoolean(false));
        host.updateSendButtonMode();

        if (host.callActive()) {
            host.setCallLoading(true);
        }

        host.showLiveProcess();
        host.setLiveStatus(ChatRunText.liveRecognizingImage());

        host.runInBackground(() -> {
            try {
                VisionInput input = resolveVisionInput(imageB64);
                host.setLiveStatus(ChatRunText.liveGenerating());

                final String vision = input.visionText;

                final String modeHint = host.inputModeHint();

                String userWithVision = VisionUserPrompt.build(modeHint, userContent, vision);
                AiClient.ChatResult result = runVisionChat(userContent, userWithVision, vision,
                        input.imageForMain, userMsgId);
                final AiClient.ChatResult fr = result;
                host.setLastToolLog(fr.toolLog == null ? "" : fr.toolLog);
                host.setLastTotalTokens(fr.totalTokens);
                host.rememberContextTokens(fr.contextTokens);
                host.setLiveStatus(ChatRunText.liveOrganizingImage());
                host.runOnUi(() -> host.afterAiReply(fr.content, fr.reasoning, userContent, null));
            } catch (Exception e) {
                android.util.Log.e("VC_IMG", "image flow error: " + e.getMessage(), e);
                if (retryImageWithAuxVision(imageB64, userContent, userMsgId, e)) {
                    return;
                }
                host.runOnUi(() -> showImageFlowFailure(e));
            }
        });
    }

    /** 视觉输入的准备结果：走辅助模型时带描述文本，走主模型时带原图。 */
    static final class VisionInput {
        final String visionText;
        final String imageForMain;

        VisionInput(String visionText, String imageForMain) {
            this.visionText = visionText;
            this.imageForMain = imageForMain;
        }
    }

    /** 按设置决定「主模型直传图片」还是「先让辅助视觉模型描述」。 */
    private VisionInput resolveVisionInput(String imageB64) throws Exception {
        if (host.settings().visionUseMainModel) {
            android.util.Log.i("VC_IMG", ChatRunText.imageDirectMode(imageB64 == null ? "null" : String.valueOf(imageB64.length())));
            host.setLiveStatus(ChatRunText.liveViewingImage());
            return new VisionInput(null, imageB64);
        }
        android.util.Log.i("VC_IMG", ChatRunText.imageAuxVisionMode(imageB64 == null ? "null" : String.valueOf(imageB64.length())));
        String visionText = AiClient.describeImage(host.settings(), imageB64, VisionUserPrompt.DESCRIBE_PROMPT);
        android.util.Log.i("VC_IMG", "describeImage result len="
                + (visionText == null ? "null" : visionText.length()) + " head="
                + (visionText == null || visionText.isEmpty()
                        ? "" : visionText.substring(0, Math.min(80, visionText.length()))));
        return new VisionInput(visionText, null);
    }

    /** 带图请求：优先走工具链，模型不支持工具时退回普通 chat。 */
    private AiClient.ChatResult runVisionChat(String userContent, String userWithVision, String vision,
                                              String imageForMain, long userMsgId) throws Exception {
        AiClient.ChatResult result;
        if (host.mainChatUsesTools()) {
            String systemPrompt = host.buildSystemPromptWithMemory(userContent);
            android.util.Log.i("VC_IMG", "systemPrompt len=" + systemPrompt.length());
            try {
                result = AiClient.chatWithTools(host.settings(), systemPrompt, host.contextSlice(userMsgId), userWithVision,
                        host.buildAllTools(), host::handleAllTool, host.maxToolIterations(), imageForMain);
                if (host.needsMemoryExtraction(userContent, result.content)) {
                    host.saveExtractedMemories(userContent, result.content);
                }
                android.util.Log.i("VC_IMG", "chatWithTools OK, reply len=" + (result.content == null ? 0 : result.content.length()));
            } catch (AiClient.ToolsUnsupportedException te) {
                android.util.Log.w("VC_IMG", "chatWithTools unsupported, fallback chat: " + te.getMessage());
                List<String> memWithVision = new ArrayList<>(host.loadMemoryContents(userContent));
                if (vision != null) {
                    memWithVision.add(VisionUserPrompt.memoryEntry(vision));
                }
                result = AiClient.chat(host.settings(), userWithVision, memWithVision, host.contextSlice(userMsgId), imageForMain);
                host.saveExtractedMemories(userContent, result.content);
            }
        } else {
            List<String> memWithVision = new ArrayList<>(host.loadMemoryContents(userContent));
            if (vision != null) {
                memWithVision.add(VisionUserPrompt.memoryEntry(vision));
            }
            result = AiClient.chat(host.settings(), userWithVision, memWithVision, host.contextSlice(userMsgId), imageForMain);
            host.saveExtractedMemories(userContent, result.content);
        }
        return result;
    }

    /** 主模型不接受图片时，改用辅助视觉模型重做一轮；成功返回 true。 */
    private boolean retryImageWithAuxVision(String imageB64, String userContent, long userMsgId, Exception cause) {
        if (!host.settings().visionUseMainModel || imageB64 == null) {
            return false;
        }
        try {
            android.util.Log.w("VC_IMG", ChatRunText.imageMainFallback(cause.getMessage()));
            final String visionText = AiClient.describeImage(host.settings(), imageB64,
                    VisionUserPrompt.DESCRIBE_PROMPT);
            String modeHint2 = host.inputModeHint();
            String userWithVision2 = VisionUserPrompt.build(modeHint2, userContent, visionText);
            List<String> mem2 = new ArrayList<>(host.loadMemoryContents(userContent));
            mem2.add(VisionUserPrompt.memoryEntry(visionText));
            AiClient.ChatResult result2 = AiClient.chat(host.settings(), userWithVision2, mem2,
                    host.contextSlice(userMsgId));
            final AiClient.ChatResult fr2 = result2;
            host.setLastToolLog(fr2.toolLog == null ? "" : fr2.toolLog);
            host.setLastTotalTokens(fr2.totalTokens);
            host.rememberContextTokens(fr2.contextTokens);
            host.runOnUi(() -> {
                host.toast(ChatRunText.auxVisionFallback());
                host.afterAiReply(fr2.content, fr2.reasoning, userContent, null);
            });
            return true;
        } catch (Exception e2) {
            android.util.Log.e("VC_IMG", ChatRunText.imageAuxFailed(e2.getMessage()), e2);
            return false;
        }
    }

    /** 带图链路彻底失败时的界面复位。 */
    private void showImageFlowFailure(Exception e) {
        host.setGeneratingStop(null);
        host.setGenerating(false);
        host.updateSendButtonMode();
        try {
            host.removeLiveProcess();
        } catch (Exception ignored) {
            // 失败复位时实时气泡可能已经拆掉
        }
        host.removeProgressBubble();
        if (host.callActive()) {
            try {
                host.setCallLoading(false);
            } catch (Exception ignored) {
                // 通话界面可能已经退出
            }
        }
        host.setStatusText(ChatRunText.imageFailedStatus());
        host.toast(ChatRunText.imageFailed(e.getMessage()));
    }
}