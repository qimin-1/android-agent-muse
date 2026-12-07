package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyLog;
import com.linyuan.app.auto.AutoReplyText;
import com.linyuan.app.auto.AutoReplyPrompts;
import com.linyuan.app.groupchat.AutoReplyNotice;
import com.linyuan.app.groupchat.AutoReplyRule;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 自动回复的一轮执行：设置→提示词→流式对话→写回会话（V3-018 外提，逻辑逐字不变）。 */
final class AutoReplyRunner {

    private static final String TAG = "VC_AUTOREPLY";

    private AutoReplyRunner() { }

static void applyRuleModel(AutoReplyService svc, AppSettings settings) {
        try {
            AutoReplyRule hit = null;
            for (AutoReplyRule r : AutoReplyRule.list(svc, true)) {
                if (r.model != null && !r.model.trim().isEmpty()) {
                    hit = r;
                    break;
                }
            }
            if (hit == null) {
                return;
            }
            settings.model = hit.model.trim();
            settings.chatModel = hit.model.trim();
            if (hit.baseUrl != null && !hit.baseUrl.trim().isEmpty()) {
                settings.baseUrl = hit.baseUrl.trim();
                settings.chatBaseUrl = hit.baseUrl.trim();
            }
            if (hit.apiKey != null && !hit.apiKey.trim().isEmpty()) {
                settings.apiKey = hit.apiKey.trim();
                settings.chatApiKey = hit.apiKey.trim();
            }
            if (hit.thinkLevel >= 0) {
                settings.thinkLevel = hit.thinkLevel;
            }
            android.util.Log.i(TAG, AutoReplyLog.ruleModel(settings.chatModel, settings.thinkLevel));
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.ruleModelFailed(t));
        }
    }

    static String run(AutoReplyService svc) throws Exception {
        AppSettings settings = AutoReplyHeadless.load(svc);
        AppDatabase db = new AppDatabase(svc);
        try {

            if (!AssistantAccessibilityService.isEnabled()) {
                AutoReplyNotice.markBlocked(svc, AutoReplyText.blockedReason());
                return AutoReplyText.blockedOutcome();
            }

            String sys = AutoReplyService.buildPromptForRunner(svc, db, settings);

            String userText = AutoReplyPrompts.wakeupText();

            // 轮数跟全局一个值（2026-10-17：原来这里夹在 12~20，用户设 500 也不作数）
            int maxIter = settings.maxToolIterations > 0 ? settings.maxToolIterations : 500;

            applyRuleModel(svc, settings);
            AiClient.ChatResult result = AiClient.chatWithToolsStream(
                    settings, sys, null, userText,
                    AutoReplyService.buildToolsForRunner(), svc::handleTool, maxIter, null);

            String reply = result == null || result.content == null ? "" : result.content.trim();
            android.util.Log.i(TAG, AutoReplyLog.result(reply));

            try {
                long cid = 0;
                // 列表现在是"最新在前"，最近的会话是第 0 个（用户 2026-10-16 定）。
                // 旧写法取 size()-1，排序一改就会把自动回复写进最旧的那个会话。
                List<AppDatabase.ConversationSummary> convs = db.listConversations();
                if (convs != null && !convs.isEmpty()) {
                    cid = convs.get(0).conversationId;
                }
                if (cid > 0) {
                    db.insertMessage("assistant",
                            AutoReplyText.replyCardHeader()
                                    + (reply.isEmpty() ? AutoReplyText.noContent() : reply),
                            null, null, 0, cid);
                }
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.writeFailed(t));
            }
            return reply.isEmpty() ? AutoReplyText.doneNoContent() : AutoReplyText.done();
        } finally {
            try { db.close(); } catch (Throwable ignored) { /* 忽略 */ }
        }
    }
}
