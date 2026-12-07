package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;

/**
 * V3-031：讨论引擎的私有载体类型与常量（原 GroupChatManager 的嵌套类）。
 *
 * <p>这些类型只在讨论循环与发言人之间传递结果，搬成包内可见的顶层类型后，
 * 引擎拆分到 GmDiscussionOps 时两边都能直接用，不再需要挂在管理器上。
 */
final class GmLoopModels {

    private GmLoopModels() { }

    static final int INSTANT_QUESTION_FROM_ROUND = 3;

    static final long ADMIN_TAKEOVER_WAIT_MS = 600000L;

    static final int MAX_ADMIN_TAKEOVER = 2;

    static final int MAX_DISCUSSION_ROUNDS = 9999;

    static final class SpeakGate {
        enum Kind { SKIP_MEMBER, BREAK, END_LIMIT, DELIVERED }

        final Kind kind;
        final SpeakOutcome outcome;

        SpeakGate(Kind kind, SpeakOutcome outcome) {
            this.kind = kind;
            this.outcome = outcome;
        }
    }

    static final class SpeakOutcome {
        final AiClient.GmSpeakResult res;
        final long durationMs;
        final boolean skipped;

        SpeakOutcome(AiClient.GmSpeakResult res, long durationMs, boolean skipped) {
            this.res = res;
            this.durationMs = durationMs;
            this.skipped = skipped;
        }
    }

    /** 一次发言请求的结果：成功时带 res 与耗时，失败时带异常（不重试）。 */
    static final class SpeakAttempt {
        final AiClient.GmSpeakResult res;
        final long durationMs;
        final Exception error;

        SpeakAttempt(AiClient.GmSpeakResult res, long durationMs, Exception error) {
            this.res = res;
            this.durationMs = durationMs;
            this.error = error;
        }
    }

    /** 一次请求失败后的下一步：重跑、等一会儿再跑，还是跳过这一位。 */
    static final class SpeakErrorStep {
        final int takeoverCount;
        final boolean retry;
        final boolean waitThenRetry;

        SpeakErrorStep(int takeoverCount, boolean retry, boolean waitThenRetry) {
            this.takeoverCount = takeoverCount;
            this.retry = retry;
            this.waitThenRetry = waitThenRetry;
        }
    }

    static final class FailureVerdict {
        enum Kind { RETRY, WAIT_THEN_RETRY, SKIP }

        final Kind kind;
        final int takeoverCount;

        FailureVerdict(Kind kind, int takeoverCount) {
            this.kind = kind;
            this.takeoverCount = takeoverCount;
        }
    }

    enum AdminWait { APPROVED, REJECTED, STOPPED }

    enum RoundOutcome { CONTINUE, SKIPPED_TO_NEXT, AWAITING_INQUIRY, END, STOP }

    static final class MemberTurn {
        final boolean spoke;
        final boolean askedNewQuestion;
        final boolean urgent;

        MemberTurn(boolean spoke, boolean askedNewQuestion, boolean urgent) {
            this.spoke = spoke;
            this.askedNewQuestion = askedNewQuestion;
            this.urgent = urgent;
        }
    }

    static final class RoundTally {
        boolean anySpoke;
        boolean urgent;
        boolean brokeForQuestion;
        boolean endLimit;
        int resumeSkipped;
    }

    /** 讨论主循环的起点：词元预算、硬停线、断点轮次与「从哪位成员之后继续」。 */
    static final class DiscussionStart {
        final int ctxBudget;
        final int ctxHardStop;
        final int startRound;
        final long resumeAfterMemberId;

        DiscussionStart(int ctxBudget, int ctxHardStop, int startRound, long resumeAfterMemberId) {
            this.ctxBudget = ctxBudget;
            this.ctxHardStop = ctxHardStop;
            this.startRound = startRound;
            this.resumeAfterMemberId = resumeAfterMemberId;
        }
    }
}