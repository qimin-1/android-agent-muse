package com.linyuan.app.groupchat;

import static com.linyuan.app.groupchat.GmLoopModels.ADMIN_TAKEOVER_WAIT_MS;
import static com.linyuan.app.groupchat.GmLoopModels.INSTANT_QUESTION_FROM_ROUND;
import static com.linyuan.app.groupchat.GmLoopModels.MAX_ADMIN_TAKEOVER;
import static com.linyuan.app.groupchat.GmLoopModels.MAX_DISCUSSION_ROUNDS;
import static com.linyuan.app.groupchat.GmLoopModels.AdminWait;
import static com.linyuan.app.groupchat.GmLoopModels.DiscussionStart;
import static com.linyuan.app.groupchat.GmLoopModels.FailureVerdict;
import static com.linyuan.app.groupchat.GmLoopModels.MemberTurn;
import static com.linyuan.app.groupchat.GmLoopModels.RoundOutcome;
import static com.linyuan.app.groupchat.GmLoopModels.RoundTally;
import static com.linyuan.app.groupchat.GmLoopModels.SpeakAttempt;
import static com.linyuan.app.groupchat.GmLoopModels.SpeakErrorStep;
import static com.linyuan.app.groupchat.GmLoopModels.SpeakGate;
import static com.linyuan.app.groupchat.GmLoopModels.SpeakOutcome;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.voice.WorkSound;

import java.util.List;

/**
 * V3-031：讨论主循环与发言人回合（原 GroupChatManager 的七个方法）。
 *
 * <p>逐语句搬移，只把 {@code this} 换成管理器引用；循环骨架、break/continue 与
 * 收尾顺序保持原样，行为由既有群聊快照/结构测试锁住。
 */
final class GmDiscussionOps {

    private GmDiscussionOps() { }

    static SpeakGate speakMemberTurn(final GroupChatManager m,
                                     final long roomId, final int round,
                                     final AppDatabase.GmMember mem, final RoomRun run,
                                     final int ctxBudget, final String pullableNamesThisRound)
            throws InterruptedException {
        AppDatabase.GmMember memNow = m.db.getGmMember(mem.id);
        if (memNow == null) {
            memNow = mem;
        }

        int spokenNow = memNow.maxMsgs > 0 ? m.db.countGmMemberSpeeches(roomId, memNow.id) : 0;
        if (!(memNow.active && (memNow.maxMsgs <= 0 || spokenNow < memNow.maxMsgs))) {
            return new SpeakGate(SpeakGate.Kind.SKIP_MEMBER, null);
        }

        AppDatabase.GmRoom roomNow = m.db.getGmRoom(roomId);
        if (roomNow != null && roomNow.maxTotalMsgs > 0 && m.db.countGmMessages(roomId) >= roomNow.maxTotalMsgs) {
            m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.gear(),
                    GmDiscussionText.messageLimit(), false, "system", 0);
            return new SpeakGate(SpeakGate.Kind.END_LIMIT, null);
        }

        if (!m.waitWhilePaused(roomId)) {
            return new SpeakGate(SpeakGate.Kind.BREAK, null);
        }

        long paceWaitMs = GmSpeakPacing.waitMs(roomNow, run.lastTurnEndAt,
                System.currentTimeMillis(), GroupChatManager.RANDOM);
        if (paceWaitMs > 0L) {
            m.ui.post(() -> {
                if (m.titleText != null && m.currentRoomId == roomId) {
                    m.titleText.setText(GmShellText.waitingTitle(mem.name, paceWaitMs));
                }

            });
            long end = System.currentTimeMillis() + paceWaitMs;

            boolean waitOk = true;
            while (System.currentTimeMillis() < end && !run.stop.get()) {
                if (!m.waitWhilePaused(roomId)) {
                    waitOk = false;
                    break;
                }
                Thread.sleep(300L);
            }

            if (run.stop.get() || !waitOk) {
                return new SpeakGate(SpeakGate.Kind.BREAK, null);
            }
        }

        try { WorkSound.resetTurn(); } catch (Exception ignored) {}

        SpeakOutcome outcome = speakMemberWithRetries(m, roomId, round, mem, run, ctxBudget,
                pullableNamesThisRound);
        if (outcome.skipped) {
            return new SpeakGate(SpeakGate.Kind.SKIP_MEMBER, outcome);
        }
        return new SpeakGate(SpeakGate.Kind.DELIVERED, outcome);
    }

    static SpeakOutcome speakMemberWithRetries(final GroupChatManager m,
                                               final long roomId, final int round,
                                               final AppDatabase.GmMember mem, final RoomRun run,
                                               final int ctxBudget, final String pullableNamesThisRound) {
        AiClient.GmSpeakResult res = null;
        long speakDurMs = 0L;
        int retryCount = 0;
        boolean skipped = false;

        int repeatRetryCount = 0;

        String lastRepeatSample = null;
        int lastRepeatCount = 0;

        int takeoverCount = 0;
        while (true) {
            AppDatabase.GmMember fetched = m.db.getGmMember(mem.id);
            if (fetched == null) {
                fetched = mem;
            }
            if (fetched == null) {
                skipped = true;
                break;
            }

            final AppDatabase.GmMember cur = fetched;
            final AiClient.SpeakLimits speakLimits = m.speakLimitsFor(roomId);
            if (cur.name != null && cur.name.contains(GmShellText.roleProbeMarker())) {
                speakLimits.toolMaxIter = 100;
            }

            SpeakAttempt attempt = m.speakMemberAttempt(roomId, round, cur, run, ctxBudget,
                    pullableNamesThisRound, retryCount > 0, speakLimits);

            if (attempt.error != null) {
                SpeakErrorStep step = m.handleSpeakError(roomId, round, cur, attempt.error,
                        retryCount, takeoverCount, run.stop.get());
                takeoverCount = step.takeoverCount;
                if (step.retry) {
                    ++retryCount;
                    continue;
                }
                if (step.waitThenRetry) {
                    if (!m.waitWhilePaused(roomId)) {
                        skipped = true;
                        break;
                    }
                    ++retryCount;
                    continue;
                }
                skipped = true;
                break;
            }

            res = attempt.res;
            speakDurMs = attempt.durationMs;

            if (res != null && res.repeatAborted) {
                lastRepeatSample = res.repeatSample;
                lastRepeatCount = res.repeatCount;
                if (m.retryAfterRepeatAbort(roomId, round, cur, res, speakLimits, repeatRetryCount)) {
                    ++repeatRetryCount;
                    continue;
                }
                m.askAdminForRepeatFailure(roomId, cur, round, lastRepeatSample, lastRepeatCount);
                skipped = true;
                break;
            }

            if (res != null && res.toolFailCount > 0) {
                if (m.retryAfterToolFail(roomId, round, cur, res, speakLimits, repeatRetryCount)) {
                    ++repeatRetryCount;
                    continue;
                }
            }

            break;
        }
        return new SpeakOutcome(res, speakDurMs, skipped);
    }

    static FailureVerdict handleSpeakFailure(final GroupChatManager m,
                                             final long roomId, final int round,
                                             final AppDatabase.GmMember cur, String err,
                                             int retryCount, int takeoverCount) {
        final GmRetryPolicy.Decision pd = GmRetryPolicy.decide(retryCount, err, cur.name);
        final int cooldownSec = pd.cooldownSec;
        final boolean rateLimited = pd.rateLimited;
        final boolean canAutoRetry = pd.canAutoRetry;
        final long waitMs = pd.waitMs;

        if (canAutoRetry) {
            m.db.setGmRoomBlockedUntil(roomId, System.currentTimeMillis() + waitMs);
        }
        String errShown = GmRetryPolicy.stripCooldownMarker(err);

        final String cardTip = pd.tip;

        m.recordSpeakFailure(roomId, round, cur, err, errShown, retryCount, cooldownSec, rateLimited, canAutoRetry);

        m.notifySpeakFailure(roomId, cur, errShown, cardTip);

        m.ui.post(() -> {
            m.renderChat();
            m.refreshStartButton();
        });
        if (canAutoRetry) {
            return new FailureVerdict(FailureVerdict.Kind.WAIT_THEN_RETRY, takeoverCount);
        }

        m.askAdminToHandleFailure(roomId, cur, round, errShown,
                rateLimited, cooldownSec, retryCount + 1);

        if (takeoverCount < MAX_ADMIN_TAKEOVER) {
            ++takeoverCount;
            m.db.setGmRoomBlockedUntil(roomId,
                    System.currentTimeMillis() + ADMIN_TAKEOVER_WAIT_MS);
            AdminWait wait = m.awaitAdminRetryDecision(roomId);
            m.adminApprovedRetry.remove(roomId);
            if (wait == AdminWait.STOPPED) {
                try { m.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Exception ignored) { }
                return new FailureVerdict(FailureVerdict.Kind.SKIP, takeoverCount);
            }
            if (wait == AdminWait.APPROVED) {
                android.util.Log.i("VC_GM", GmRunLog.adminApprovedRetry(cur.name));
                return new FailureVerdict(FailureVerdict.Kind.RETRY, takeoverCount);
            }
            try { m.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Exception ignored) { }
        } else {
            android.util.Log.w("VC_GM", GmRunLog.takeoverExhausted(cur.name, takeoverCount));
        }
        android.util.Log.w("VC_GM", GmRunLog.skipUnapproved(cur.name));
        return new FailureVerdict(FailureVerdict.Kind.SKIP, takeoverCount);
    }

    static RoundOutcome finishRound(final GroupChatManager m,
                                    final long roomId, final int round, final boolean anySpokeThisRound,
                                    final int resumeSkipped, final boolean brokeForQuestion,
                                    final boolean urgentQuestion, final RoomRun run) {
        if (run.stop.get()) {
            return RoundOutcome.STOP;
        }

        boolean onlyResumeSkipped = GmRoundEnd.onlyResumeSkipped(anySpokeThisRound, resumeSkipped, brokeForQuestion);
        if (onlyResumeSkipped) {

            m.db.setGmRoomProgress(roomId, round + 1, 0L);
            m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.gear(),
                    GmRoundText.resumeSkipped(resumeSkipped, round + 1),
                    false, "system", 0);
            m.ui.post(m::renderChat);
            return RoundOutcome.SKIPPED_TO_NEXT;
        }

        if (m.pauseForRoundInquiry(roomId, round, urgentQuestion, run)) {
            return RoundOutcome.AWAITING_INQUIRY;
        }

        m.processRoundEndOrderRequests(roomId, round);

        RoundOutcome minorityEnd = m.advanceMinorityPhase(roomId, round, run);
        if (minorityEnd != null) {
            return minorityEnd;
        }

        Convergence conv = m.computeConvergence(roomId, run);
        if (!anySpokeThisRound) {
            run.allSilentRounds++;
        } else {
            run.allSilentRounds = 0;
        }
        GmRoundEnd.Kind endKind = GmRoundEnd.decide(conv, anySpokeThisRound, run.allSilentRounds);
        if (m.announceRoundEnd(roomId, conv, endKind)) {
            return RoundOutcome.END;
        }

        m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.gear(),
                GmRoundText.roundSummary(round, conv.confirmed, conv.active),
                false, "system", 0);
        m.ui.post(m::renderChat);
        return RoundOutcome.CONTINUE;
    }

    static RoundTally runRoundMembers(final GroupChatManager m,
                                      long roomId, int round, int startRound, long resumeAfterMemberId,
                                      List<AppDatabase.GmMember> members, RoomRun run, int ctxBudget,
                                      String pullableNamesThisRound)
            throws InterruptedException {
        RoundTally tally = new RoundTally();
        int resumeSkipUntil = round == startRound
                ? GmResumeAnchor.skipUntilIndex(members, resumeAfterMemberId) : -1;
        for (int mi = 0; mi < members.size(); mi++) {
            final AppDatabase.GmMember mem = members.get(mi);
            if (run.stop.get()) {
                break;
            }

            if (round == startRound && GmResumeAnchor.skipForResume(
                    mi, mem.id, resumeSkipUntil, resumeAfterMemberId)) {
                ++tally.resumeSkipped;
                continue;
            }

            SpeakGate gate = speakMemberTurn(m, roomId, round, mem, run, ctxBudget, pullableNamesThisRound);
            if (gate.kind == SpeakGate.Kind.SKIP_MEMBER) {
                continue;
            }
            if (gate.kind == SpeakGate.Kind.BREAK) {
                break;
            }
            if (gate.kind == SpeakGate.Kind.END_LIMIT) {
                tally.endLimit = true;
                run.stop.set(true);
                break;
            }
            AiClient.GmSpeakResult res = gate.outcome.res;
            long speakDurMs = gate.outcome.durationMs;

            if (run.stop.get()) {
                break;
            }
            if (res == null) {
                continue;
            }

            if (applyMemberTurn(m, roomId, round, mem, res, run, speakDurMs, tally)) {
                break;
            }
        }
        return tally;
    }

    /** 把一次成功的发言记进本轮 tally 并刷新界面；返回 true 表示本轮到此为止（提问中断）。 */
    static boolean applyMemberTurn(final GroupChatManager m, final long roomId, final int round,
                                   final AppDatabase.GmMember mem, final AiClient.GmSpeakResult res,
                                   final RoomRun run, final long speakDurMs, final RoundTally tally) {
        MemberTurn turn = m.applySpeakResult(roomId, round, mem, res, run, speakDurMs);
        if (turn.spoke) {
            tally.anySpoke = true;
        }
        if (turn.urgent) {
            tally.urgent = true;
        }

        if (round >= INSTANT_QUESTION_FROM_ROUND && turn.askedNewQuestion) {
            tally.brokeForQuestion = true;
            return true;
        }

        m.ui.post(() -> {
            m.renderChat();
            m.refreshRetryButton();
            m.refreshConfirmButton();
        });
        return false;
    }

    static void runDiscussionLoop(final GroupChatManager m, final long roomId, final RoomRun run) {
        final DiscussionStart start = m.prepareDiscussion(roomId, run);
        boolean naturalEnd = false;

        try {

            if (m.pauseForPendingInquiry(roomId, run)) {
                return;
            }
            for (int round = start.startRound; round <= MAX_DISCUSSION_ROUNDS && !run.stop.get(); ++round) {

                if (m.stopForContextLimit(roomId, start.ctxBudget, start.ctxHardStop)) {
                    naturalEnd = true;
                    break;
                }

                m.announcePhaseIfNeeded(roomId, round);

                List<AppDatabase.GmMember> members = m.orderMembersForRound(m.db.listGmMembers(roomId));

                if (run.minorityPhase) {
                    Convergence leaveConv = m.computeConvergence(roomId, run);
                    members = GmRoundPlan.narrowToMinority(
                            members, leaveConv.notConfirmed, run.pulledMemberIds);
                }
                final String pullableNamesThisRound = run.minorityPhase ? m.buildPullableNames(roomId, run) : null;

                RoundTally tally = runRoundMembers(m, roomId, round, start.startRound, start.resumeAfterMemberId,
                        members, run, start.ctxBudget, pullableNamesThisRound);
                if (tally.endLimit) {
                    naturalEnd = true;
                }

                RoundOutcome roundOutcome = finishRound(m, roomId, round, tally.anySpoke,
                        tally.resumeSkipped, tally.brokeForQuestion, tally.urgent, run);
                if (roundOutcome == RoundOutcome.SKIPPED_TO_NEXT) {
                    continue;
                }
                if (roundOutcome == RoundOutcome.AWAITING_INQUIRY) {
                    return;
                }
                if (roundOutcome == RoundOutcome.END) {
                    naturalEnd = true;
                    break;
                }
                if (roundOutcome == RoundOutcome.STOP) {
                    break;
                }
            }

            if (!run.stop.get()) {
                naturalEnd = true;
            }
        } catch (Throwable t) {
            String msg = String.valueOf(t.getMessage());
            try {
                m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.warn(),
                        GmRunNotices.crashNotice(msg), false, "system", 0);
            } catch (Throwable ignored) {

            }
        } finally {
            teardownDiscussion(m, roomId, run, naturalEnd);
        }
    }

    static void teardownDiscussion(final GroupChatManager m,
                                   final long roomId, final RoomRun run, boolean naturalEnd) {
        if (naturalEnd) {
            try { m.db.clearGmRoomProgress(roomId); } catch (Throwable ignored) { }
        }

        m.roomRuns.remove(roomId);

        if (m.roomRuns.isEmpty()) {
            m.endBgWork("discuss");
        }

        m.ui.post(() -> m.resetRoomBuf(roomId));
        if (m.runningRoomId == roomId) {
            m.running = false;
            m.runningRoomId = 0L;
        }
        try { m.db.setGmRoomBlockedUntil(roomId, 0L); } catch (Throwable ignored) { }

        final boolean wasWatching = m.isVisible() && m.viewRoomId == roomId;
        if (!wasWatching && !run.awaitingInquiry) {
            try {
                AppDatabase.GmRoom room = m.db.getGmRoom(roomId);
                if (room != null) {
                    String t = GmShellText.roomTitle(room.title);

                    try { WorkSound.play(m.activity, WorkSound.EV_DONE, true); } catch (Exception ignored) {}

                    com.linyuan.app.groupchat.ChatNotifier.playAlertInApp(
                            m.activity.getApplicationContext(), true);
                    com.linyuan.app.groupchat.ChatNotifier.notifyGroupDone(
                            m.activity.getApplicationContext(), roomId, t, GmNotifyText.doneTitle());
                }
            } catch (Exception e) {
                android.util.Log.w("VC_GM", GmRunLog.endNotifyFailed(e.getMessage()));
            }
        }
        m.ui.post(() -> {
            try {
                if (m.activity.isFinishing() || m.activity.isDestroyed()) {
                    return;
                }
                m.renderChat();
                m.refreshStartButton();
                AppDatabase.GmRoom r = m.db.getGmRoom(roomId);
                if (m.titleText != null && r != null && m.currentRoomId == roomId) {
                    m.titleText.setText(GmShellText.roomTitle(r.title));
                }
            } catch (Throwable ignored) {

            }
        });
    }
}