package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-031：管理员侧的两个异步回合（原 GroupChatManager.runAdminTurn / runAdminOrderReview）。
 *
 * <p>只做参数搬运与状态读写，流式回调、落库和界面刷新仍由 GroupChatManager 的既有方法完成。
 */
final class GmAdminOps {

    private GmAdminOps() { }

    static void runAdminTurn(final GroupChatManager m,
                             final long roomId, final String userText,
                             final java.util.concurrent.atomic.AtomicBoolean stopFlag) {
        final StringBuilder thinkBuf = new StringBuilder();
        final StringBuilder toolBuf = new StringBuilder();
        final String[] streamed = new String[]{""};

        m.beginBgWork("admin");
        try {
            AppSettings st = m.adminSettings(roomId);
            int ctxLimit = m.adminContextLimit(roomId);

            List<AppDatabase.GmMember> members = m.db.listGmMembers(roomId);
            AppDatabase.GmRoom room = m.db.getGmRoom(roomId);
            String sys = AiClient.buildAdminSystemPrompt(
                    GmShellText.roomTitle(room == null ? null : room.title),
                    members.size(), countActive(members))
                    + GmContextText.capNote(ctxLimit);

            List<AppDatabase.MessageItem> history =
                    GmAdminHistory.build(m.db.listGmAdminMessages(roomId, 1000), userText);

            final AiClient.StreamListener listen = m.adminTurnListener(roomId, thinkBuf, toolBuf, streamed);
            AiClient.ChatResult res = AiClient.chatWithToolsStream(
                    st, sys, history, userText,
                    AiClient.buildAdminTools(), (name, args) -> m.handleAdminTool(roomId, name, args),
                    m.adminIters(st), listen, stopFlag);

            res = m.recheckPhantomClaim(roomId, res, st, sys, history, userText, listen, stopFlag);

            final boolean paused = stopFlag.get();
            String answer = GmAdminAnswerText.choose(
                    res != null ? res.content : null, streamed[0], paused);

            String toolLog = res != null && res.toolLog != null && !res.toolLog.trim().isEmpty()
                    ? res.toolLog.trim() : toolBuf.toString().trim();

            m.saveAdminTurnResult(roomId, stopFlag, userText, answer,
                    res != null && res.reasoning != null && !res.reasoning.isEmpty()
                            ? res.reasoning : thinkBuf.toString(),
                    toolLog);
        } catch (Exception e) {
            m.saveAdminTurnFailure(roomId, stopFlag, userText, e, toolBuf);
        } finally {
            m.endBgWork("admin");
        }
    }

    static void runAdminOrderReview(final GroupChatManager m,
                                    long roomId, int round, List<AppDatabase.GmFeedback> orders)
            throws Exception {
        AppDatabase.GmRoom room = m.db.getGmRoom(roomId);
        List<AppDatabase.GmMember> members = m.db.listGmMembers(roomId);
        String sys = AiClient.buildAdminSystemPrompt(
                GmShellText.roomTitle(room == null ? null : room.title),
                members.size(), countActive(members));

        String task = GmAdminPrompts.orderReview(round, orders);

        AppSettings st = m.adminSettings(roomId);
        final StringBuilder thinkBuf = new StringBuilder();
        final StringBuilder toolBuf = new StringBuilder();
        final String[] streamed = new String[]{""};
        AiClient.ChatResult res = AiClient.chatWithToolsStream(
                st, sys, new ArrayList<AppDatabase.MessageItem>(), task.toString(),
                AiClient.buildAdminTools(), (name, args) -> m.handleAdminTool(roomId, name, args),
                m.adminIters(st), orderReviewListener(thinkBuf, toolBuf, streamed));

        String answer = res != null && res.content != null && !res.content.trim().isEmpty()
                ? res.content.trim() : streamed[0].trim();
        if (answer.isEmpty()) {
            answer = GmAdminNotices.orderReviewFallback();
        }
        String toolLog = res != null && res.toolLog != null && !res.toolLog.trim().isEmpty()
                ? res.toolLog.trim() : toolBuf.toString().trim();

        m.db.insertGmAdminMessage(roomId, "assistant",
                GmAdminNotices.orderReviewMessage(round, answer),
                res != null && res.reasoning != null ? res.reasoning : thinkBuf.toString(),
                true, toolLog);

        final String firstLine = GmAdminNotices.alertPreview(answer);
        try {
            com.linyuan.app.groupchat.ChatNotifier.notifyGroupFailure(
                    m.activity.getApplicationContext(), roomId,
                    GmShellText.roomTitle(room == null ? null : room.title),
                    GmAdminNotices.adminAlertTitle(),
                    firstLine + GmAdminNotices.adminAlertOpenHint());
        } catch (Exception ignored) { }

        m.ui.post(() -> {
            m.refreshAdminButtonBadge();
            m.refreshAdminCardBadges();
            if (m.currentRoomId == roomId && m.currentPage == 7) {
                m.showAdminPage();
            }
        });
    }

    /** 在册成员数：管理员提示词里要说清「几位在册、几位在场」。 */
    static int countActive(List<AppDatabase.GmMember> members) {
        int active = 0;
        for (AppDatabase.GmMember gm : members) {
            if (gm.active) {
                active++;
            }
        }
        return active;
    }

    /** 管理员订单复核的流式收集：思考进 thinkBuf，正文进 streamed，工具行进 toolBuf。 */
    static AiClient.StreamListener orderReviewListener(final StringBuilder thinkBuf,
                                                       final StringBuilder toolBuf,
                                                       final String[] streamed) {
        return new AiClient.StreamListener() {
            public void onReasoningDelta(String delta) {
                thinkBuf.append(delta);
            }

            public void onContentDelta(String delta) {
                streamed[0] += delta;
            }

            public void onToolStart(String name, String argSummary) {
                if (toolBuf.length() > 0) {
                    toolBuf.append("\n");
                }
                toolBuf.append(GmText.toolCallLine(name, argSummary));
            }

            public void onToolEnd(String name, String resultSummary) {
                if (toolBuf.length() > 0) {
                    toolBuf.append("\n");
                }
                toolBuf.append(GmText.toolResultLine(name, resultSummary));
            }
        };
    }
}