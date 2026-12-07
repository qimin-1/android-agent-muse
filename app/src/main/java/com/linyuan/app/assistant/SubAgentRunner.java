package com.linyuan.app.assistant;

import com.linyuan.app.AssistantPanel;
import com.linyuan.app.ui.SubAgentLog;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.ai.AiClient;

import static com.linyuan.app.assistant.AgentToolHandler.buildSystemPrompt;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.data.AppDatabase;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class SubAgentRunner {

    public static final int DEFAULT_CTX_TOKENS = 1000000;

    public static JSONArray buildTools(SubAgentHost act, List<String> granted) {
        return SubAgentCatalog.buildTools(act, granted);
    }

    /** 主助手在面板里勾选的那套工具（派活/管理两个由 fullAssistantTools 单独补）。 */
    static List<String> grantedToolsFromPrefs(android.content.Context c) {
        return SubAgentCatalog.grantedToolsFromPrefs(c);
    }

    /** 面板里说话用的那一整套工具：勾选的 + 派活 + 管理。 */
    public static JSONArray fullAssistantTools(SubAgentHost act, String agentId) throws Exception {
        return SubAgentCatalog.fullAssistantTools(act, agentId);
    }

    static int ctxOf(SubAgentStore.Sub sub) { return SubAgentBits.ctxOf(sub); }

    public static String run(SubAgentHost act, SubAgentStore.Sub sub, String task) {
        return run(act, sub, task, "");
    }

    public static String run(SubAgentHost act, SubAgentStore.Sub sub, String task, String caller) {
        return run(act, sub, task, caller, null);
    }

    /**
     * 跑一次子智能体（阻塞到跑完）。stop 非空时可被外面叫停 —— 灵动岛连点三下暂停屏幕操作员走这里。
     *
     * <p>面板/主助手用的入口是 {@link #dispatch}：立刻回真回执、后台并行跑、跑完叫醒主助手
     * （用户 2026-10-16 定：不必一直卡着等它，不然根本没法并行）。
     */
    public static String run(SubAgentHost act, SubAgentStore.Sub sub, String task, String caller,
                             java.util.concurrent.atomic.AtomicBoolean stop) {
        if (stop != null && stop.get()) return err("Stopped before it started");
        if (sub == null) return err("No such sub-agent");
        if (!sub.usable()) return err("Sub-agent \"" + sub.name + "\" is not set up yet (needs a provider + model)");
        String t = task == null ? "" : task.trim();
        if (t.isEmpty()) return err("No task content given");

        int ctxBudget = sub.ctxTokens > 0 ? sub.ctxTokens : DEFAULT_CTX_TOKENS;
        int digestCap = Math.max(4000, ctxBudget * 2);

        List<String> granted = sub.toolList();
        if (granted.isEmpty()) granted = SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS);

        long startAt = System.currentTimeMillis();
        SubAgentLog.Run log = startRunLog(sub, caller, t, granted, startAt);

        try {
            AppSettings s = act.buildAssistantSettings(sub.model, sub.baseUrl, sub.apiKey, sub.thinkLevel);
            String sys = buildSystemPrompt(sub, granted);
            AgentToolHandler handler = new AgentToolHandler(act);
            handler.digestCap = digestCap;
            AiClient.ChatResult r = firstPass(act, s, sys, t, granted, handler, stop);
            String out = r == null || r.content == null ? "" : r.content.trim();
            int toolCalls = countLines(r == null ? null : r.toolLog);
            appendToolNodes(log, handler, r);

            if (out.isEmpty()) {
                android.util.Log.w("VC_SUBAGENT", SubAgentRunText.toolOnlyLog(sub.name,
                        r == null ? null : String.valueOf(r.toolLog == null ? 0 : r.toolLog.length())));
                String digest = handler.digest();
                if (digest.isEmpty()) return digestEmptyFailure(act, sub, log, startAt);
                log.steps.add(node("DECIDE", SubAgentRunText.judgeOnlyResearch(),
                        SubAgentRunText.actionRetryWithoutTools(), SubAgentRunText.resultRetried(), ""));
                out = retryWithoutTools(s, sys, t, digest, stop);
            }

            if (out.isEmpty()) return noContentFailure(act, sub, log, startAt);

            boolean cut = r != null && r.truncated;
            out = recordOutcome(log, out, cut, toolCalls);
            finish(act, sub, log, startAt, out, cut);
            return successPayload(sub, out, cut);
        } catch (Throwable e) {
            return failurePayload(act, sub, log, startAt, e);
        }
    }

    private static SubAgentLog.Run startRunLog(SubAgentStore.Sub sub, String caller, String t,
                                               List<String> granted, long startAt) {
        SubAgentLog.Run log = new SubAgentLog.Run();
        log.at = startAt;
        log.caller = caller == null ? "" : caller.trim();
        log.task = t;
        log.steps.add(node("DECIDE", SubAgentRunText.judgeReceived(),
                SubAgentRunText.actionDuty(brief(sub.purpose, 60)), SubAgentRunText.resultAccepted(), ""));
        String toolNames = SubAgentToolCatalog.toolsText(granted);
        if (!toolNames.isEmpty()) {
            log.steps.add(node("OBSERVE", SubAgentRunText.judgeToolsSeen(),
                    SubAgentRunText.actionTools(toolNames), SubAgentRunText.resultConfirmed(), ""));
        }
        return log;
    }

    private static AiClient.ChatResult firstPass(SubAgentHost act, AppSettings s, String sys, String t,
                                                 List<String> granted, AgentToolHandler handler,
                                                 java.util.concurrent.atomic.AtomicBoolean stop) throws Exception {
        return AiClient.chatWithToolsStream(
                s, sys, new ArrayList<AppDatabase.MessageItem>(), t,
                buildTools(act, granted), handler, maxIters(act.context()), null, stop, null);
    }

    private static String retryWithoutTools(AppSettings s, String sys, String t, String digest,
                                            java.util.concurrent.atomic.AtomicBoolean stop) throws Exception {
        String wrapTask = "[Original task]\n" + t
                + "\n\n[Data gathered so far]\n" + digest
                + "\n\nDo no further research. Write the task result now, based solely on the data above.";
        AiClient.ChatResult r2 = AiClient.chatWithToolsStream(
                s, sys, new ArrayList<AppDatabase.MessageItem>(), wrapTask,
                null, null, 1, null, stop, null);
        return r2 == null || r2.content == null ? "" : r2.content.trim();
    }

    private static String digestEmptyFailure(SubAgentHost act, SubAgentStore.Sub sub,
                                             SubAgentLog.Run log, long startAt) {
        log.outcome = "fail";
        log.summary = SubAgentRunText.summaryNoConclusion();
        log.steps.add(node("EXCEPTION", SubAgentRunText.judgeNoMoreResearch(),
                SubAgentRunText.actionStopAndReport(), SubAgentRunText.resultFail(),
                SubAgentRunText.remarkIdleNoOutput()));
        finish(act, sub, log, startAt, "" , false);
        return err("Sub-agent \"" + sub.name + "\" produced no result (it kept gathering data but never wrote a conclusion)");
    }

    private static String noContentFailure(SubAgentHost act, SubAgentStore.Sub sub,
                                           SubAgentLog.Run log, long startAt) {
        log.outcome = "fail";
        log.summary = SubAgentRunText.summaryNoContent();
        log.steps.add(node("EXCEPTION", SubAgentRunText.judgeNoBodyTwice(),
                SubAgentRunText.actionStopAndReport(), SubAgentRunText.resultFail(),
                SubAgentRunText.remarkModelNoOutput()));
        finish(act, sub, log, startAt, "", false);
        return err("Sub-agent \"" + sub.name + "\" returned no content");
    }

    private static String recordOutcome(SubAgentLog.Run log, String out, boolean cut, int toolCalls) {
        boolean narr = looksLikeNarration(out);
        log.steps.add(node(narr ? "EXCEPTION" : "OUTPUT",
                narr ? SubAgentRunText.judgeNarration() : SubAgentRunText.judgeDeliverable(),
                SubAgentRunText.actionDelivered(out.length()),
                narr ? SubAgentRunText.resultNotQualified() : SubAgentRunText.resultSuccess(),
                narr ? SubAgentRunText.remarkFourPartFormat() : ""));
        log.outcome = (cut || narr) ? "part" : "ok";
        if (narr) {
            log.lesson = SubAgentRunText.lessonNarration();
            out = SubAgentRunText.narrationPrefix() + out;
        }
        log.summary = brief(out, 160);
        if (!narr && toolCalls == 0) {
            log.lesson = SubAgentRunText.lessonNoTools();
        }
        return out;
    }

    private static String successPayload(SubAgentStore.Sub sub, String out, boolean cut) throws Exception {
        JSONObject o = new JSONObject();
        o.put("success", true);
        o.put("agent", sub.name);
        o.put("content", out);
        if (cut) o.put("truncated", true);
        return o.toString();
    }

    private static String failurePayload(SubAgentHost act, SubAgentStore.Sub sub, SubAgentLog.Run log,
                                         long startAt, Throwable e) {
        String m = e.getMessage();
        log.outcome = "fail";
        log.summary = SubAgentRunText.summaryError(brief(m, 100));
        log.steps.add(node("EXCEPTION", SubAgentRunText.judgeUpstreamError(),
                SubAgentRunText.actionStopAndReport(), SubAgentRunText.resultFail(), brief(m, 60)));
        finish(act, sub, log, startAt, "", false);
        return err("Sub-agent \"" + sub.name + "\" failed: " + (m == null ? e.toString() : m));
    }


    // ── 异步派活：真回执 + 后台并行 + 跑完唤醒主助手（用户 2026-10-16 定） ──────────────────

    /** 一个正在后台跑的子智能体活儿。 */
    /**
     * 工具轮数上限：跟主对话/面板同一个来源（voice_companion 的 maxToolIterations）。
     *
     * <p>2026-10-17 改：原来这里写死 8、定时激活写死 6、面板夹在 20 —— 三个数各管一段，
     * 用户在设置里填多少都不作数。现在只有一处可配，全读它。
     */
    public static int maxIters(android.content.Context c) { return SubAgentBits.maxIters(c); }

    public static final class Job {
        public final String id;
        public final SubAgentStore.Sub sub;
        final String caller;
        public final String task;
        public final long startedAt = System.currentTimeMillis();
        final java.util.concurrent.atomic.AtomicBoolean stop =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        public volatile String state = SubAgentJobText.running();
        volatile String result = "";
        /** 延迟派发：到点才开始（0 = 立刻）。等待期间状态是「等时间到」。 */
        public volatile long dueAt = 0L;
        Job(String id, SubAgentStore.Sub sub, String caller, String task) {
            this.id = id;
            this.sub = sub;
            this.caller = caller;
            this.task = task;
        }
    }

    private static final java.util.LinkedHashMap<String, Job> JOBS = new java.util.LinkedHashMap<>();

    public static List<Job> jobs() {
        synchronized (JOBS) { return new ArrayList<>(JOBS.values()); }
    }

    /** 给主助手看的"现在有哪些活儿在跑"。 */
    public static String jobsText() { return SubAgentBits.jobsText(); }

    /** 带屏幕工具的活儿（屏幕操作员）—— 灵动岛连点三下只暂停这些。 */
    private static boolean usesScreenTools(SubAgentStore.Sub sub) {
        return SubAgentBits.usesScreenTools(sub);
    }

    /**
     * 派活（异步）：立刻回真回执，活儿在后台线程跑；跑完写进助手会话并唤醒主助手跑下一轮。
     *
     * <p>同一个子智能体同时只允许一个活儿（两个一起跑会抢同一套屏幕、同一份日志）；
     * 不同子智能体可以并行。
     */
    public static String dispatch(final android.content.Context ctx, final SubAgentHost act,
                           final SubAgentStore.Sub sub, final String task, final String caller) {
        return dispatch(ctx, act, sub, task, caller, 0);
    }

    /**
     * 派活（异步，可延迟）。
     *
     * <p>2026-10-17 加 delayMinutes：用户说「6 分钟后再做」时，助手以前只能
     * "先派出去、在任务里写别立刻开始"，子智能体照做空跑，助手又以为没做、重派一遍 ——
     * 于是手机上就"提前动起来了"。现在延迟由系统管：到点才真正开跑。
     */
    public static String dispatch(final android.content.Context ctx, final SubAgentHost act,
                           final SubAgentStore.Sub sub, final String task, final String caller,
                           final int delayMinutes) {
        if (sub == null) return err("No such sub-agent");
        if (!sub.usable()) return err("Sub-agent \"" + sub.name + "\" is not set up yet (needs a provider + model)");
        final String t = task == null ? "" : task.trim();
        if (t.isEmpty()) return err("No task content given");
        final long delayMs = Math.max(0, Math.min(24 * 60, delayMinutes)) * 60_000L;
        final DispatchClaim claim = claimJob(sub, caller, t, delayMs);
        if (claim.error != null) return claim.error;
        final Job job = claim.job;
        final String thName = "vc-sub-" + (sub.name == null || sub.name.isEmpty() ? "agent" : sub.name);
        Thread th = new Thread(() -> runDispatchedJob(ctx, act, sub, t, caller, job), thName);
        th.setDaemon(true);
        th.start();
        return dispatchReceipt(sub, job, delayMs, delayMinutes);
    }

    /** 占位：同一子智能体只允许一个活儿。要么拿到 job，要么拿到「已经在跑」的错误回执。 */
    private static DispatchClaim claimJob(SubAgentStore.Sub sub, String caller, String t, long delayMs) {
        synchronized (JOBS) {
            for (Job j : JOBS.values()) {
                if (j.sub != null && sub.id != null && sub.id.equals(j.sub.id)) {
                    return new DispatchClaim(null, err("Sub-agent \"" + sub.name + "\" is already running a job (job " + j.id
                            + "). It reports back on its own - do not dispatch the same job twice. "
                            + "Use manage_subagent action=stop if it really has to be stopped."));
                }
            }
            Job job = new Job("job" + System.currentTimeMillis(), sub, caller, t);
            if (delayMs > 0) {
                job.dueAt = System.currentTimeMillis() + delayMs;
                job.state = SubAgentJobText.waiting();
            }
            JOBS.put(job.id, job);
            return new DispatchClaim(job, null);
        }
    }

    private static final class DispatchClaim {
        final Job job;
        final String error;

        DispatchClaim(Job job, String error) {
            this.job = job;
            this.error = error;
        }
    }

    /** 后台跑一个已占位的活儿：等延迟 → 跑 → 记结果 → 收尾 → 回报主助手。 */
    private static void runDispatchedJob(final android.content.Context ctx, final SubAgentHost act,
                                         final SubAgentStore.Sub sub, final String t, final String caller,
                                         final Job job) {
        try {
            // 延迟派发：到点之前一直等（可被叫停打断，不必等满）
            if (!awaitStart(job)) return;
            AiClient.bindGenerationToken(job.stop);
            String res = run(act, sub, t, caller, job.stop);
            recordJobOutcome(job, res);
        } catch (Throwable e) {
            job.result = SubAgentJobText.error(
                    e.getMessage() == null ? e.toString() : e.getMessage());
            job.state = SubAgentJobText.failed();
        } finally {
            try { AiClient.clearGenerationToken(); } catch (Throwable ignored) { }
            synchronized (JOBS) { JOBS.remove(job.id); }
        }
        try {
            afterJob(ctx, sub, job);
        } catch (Throwable t2) {
            android.util.Log.w("VC_SUBAGENT", SubAgentJobText.afterJobFailed(t2.getMessage()));
        }
    }

    /** 延迟派发：等到 dueAt 才开跑；被叫停或线程被中断返回 false（不回报）。 */
    private static boolean awaitStart(Job job) {
        if (job.dueAt <= 0) return true;
        long left = job.dueAt - System.currentTimeMillis();
        while (left > 0 && !job.stop.get()) {
            long step = Math.min(left, 1000L);
            try { Thread.sleep(step); } catch (InterruptedException ie) { return false; }
            left = job.dueAt - System.currentTimeMillis();
        }
        if (job.stop.get()) { job.state = SubAgentJobText.stopped(); return false; }
        job.state = SubAgentJobText.running();
        return true;
    }

    /** 把子智能体的回执解析成结果正文与终态（成功 / 失败 / 已叫停）。 */
    private static void recordJobOutcome(Job job, String res) {
        try {
            JSONObject o = new JSONObject(res);
            job.result = o.optString("content", o.optString("error", res));
            if (!o.optBoolean("success", false)) {
                job.state = job.stop.get() ? SubAgentJobText.stopped() : SubAgentJobText.failed();
            } else {
                job.state = job.stop.get() ? SubAgentJobText.stopped() : SubAgentJobText.done();
            }
        } catch (Exception e) {
            job.result = res == null ? "" : res;
            job.state = SubAgentJobText.done();
        }
    }

    /** 派活成功的回执 JSON（立刻派 / 延迟派两种提示语）。 */
    private static String dispatchReceipt(SubAgentStore.Sub sub, Job job, long delayMs, int delayMinutes) {
        try {
            JSONObject ok = new JSONObject().put("success", true)
                    .put("status", "dispatched")
                    .put("agent", sub.name)
                    .put("job", job.id);
            if (delayMs > 0) {
                ok.put("note", SubAgentJobText.dispatchDueNote(delayMinutes));
            } else {
                ok.put("note", SubAgentJobText.dispatchNowNote());
            }
            return ok.toString();
        } catch (Exception e) {
            return "{\"success\":true,\"status\":\"dispatched\"}";
        }
    }

    /** 叫停在跑的活儿：who 为空 = 全部；screenOnly = 只停带屏幕工具的（灵动岛连点三下）。返回停掉几个。 */
    public static int stopJobs(String who, boolean screenOnly) {
        int n = 0;
        String w = who == null ? "" : who.trim();
        for (Job j : jobs()) {
            if (j.sub == null) continue;
            if (!w.isEmpty() && !w.equals(j.sub.name) && !w.equals(j.sub.id)) continue;
            if (screenOnly && !usesScreenTools(j.sub)) continue;
            j.stop.set(true);
            j.state = SubAgentJobText.stopped();
            try { AiClient.abortGeneration(j.stop); } catch (Throwable ignored) { }
            android.util.Log.i("VC_SUBAGENT", SubAgentJobText.stopLog(j.id, j.sub.name));
            ++n;
        }
        return n;
    }

    /** 子智能体跑完：结果写进助手会话，然后唤醒主助手跑一轮，由它决定下一步。 */
    private static void afterJob(android.content.Context ctx, SubAgentStore.Sub sub, Job job) {
        String name = sub == null ? "" : sub.name;
        String body = job.result == null || job.result.trim().isEmpty()
                ? SubAgentJobText.emptyResult(job.state) : job.result.trim();
        long cost = (System.currentTimeMillis() - job.startedAt) / 1000;
        String note = SubAgentJobText.reportNote(name, body, job.id, cost, job.state);
        AppDatabase db = new AppDatabase(ctx);
        try {
            android.content.SharedPreferences pp =
                    ctx.getSharedPreferences(AssistantPanel.PREFS, android.content.Context.MODE_PRIVATE);
            long convId = pp.getLong("convId", 0);
            if (convId > 0) db.insertMessage("assistant", note, null, null, 0, convId, true);
            // 被叫停的活儿不再唤醒主助手（2026-10-17）：用户/主助手已经决定不要这个结果了，
            // 再跑一轮等于"停了又自己动起来"，正是用户反馈的那个现象。
            if (job.stop.get() || SubAgentJobText.stopped().equals(job.state)) {
                android.util.Log.i("VC_SUBAGENT", SubAgentJobText.stoppedNoWake(job.id));
                return;
            }
            String model = pp.getString("model", "");
            String baseUrl = pp.getString("baseUrl", "");
            String apiKey = pp.getString("apiKey", "");
            int lv = pp.getInt("thinkLevel", -1);
            String rolePrompt = pp.getString("role_main", "");
            List<AppDatabase.MessageItem> hist = convId > 0
                    ? db.listRecentMessagesInConversation(convId, 40)
                    : new ArrayList<AppDatabase.MessageItem>();
            SubAgentHost act = SubAgentHosts.current();
            if (act == null) act = SubAgentHosts.wake(ctx);
            if (act == null) {
                android.util.Log.w("VC_SUBAGENT", SubAgentJobText.hostUnavailable());
                return;
            }
            String sys = act.buildAssistantPrompt(SubAgentJobText.promptTag(), rolePrompt)
                    + act.buildAssistantSubAgentBlock("main") + reportFraming();
            AiClient.ChatResult r = AsstTurn.run(ctx, model, baseUrl, apiKey, lv, sys, hist, note,
                    maxIters(ctx));
            String out = r == null || r.content == null ? "" : r.content.trim();
            if (!out.isEmpty() && convId > 0) {
                db.insertMessage("assistant", out, null, null, 0, convId, true);
            }
            android.util.Log.i("VC_SUBAGENT", SubAgentJobText.followupTurn(out.length()));
        } catch (Throwable t) {
            android.util.Log.w("VC_SUBAGENT", SubAgentJobText.afterJobFailed(t.getMessage()));
        } finally {
            try { db.close(); } catch (Exception ignored) { }
        }
    }

    private static String reportFraming() { return SubAgentBits.reportFraming(); }

    /** 交回来的是不是"过程碎碎念"（不是汇报）——这种不许标 ok（用户 2026-10-16 定）。 */
    private static boolean looksLikeNarration(String out) { return SubAgentBits.looksLikeNarration(out); }

    private static void finish(SubAgentHost act, SubAgentStore.Sub sub, SubAgentLog.Run log,
                               long startAt, String out, boolean cut) {
        SubAgentBits.finish(act, sub, log, startAt, out, cut);
    }

    private static void appendToolNodes(SubAgentLog.Run log, AgentToolHandler handler,
                                        AiClient.ChatResult r) {
        SubAgentBits.appendToolNodes(log, handler, r);
    }

    private static int countLines(String s) { return SubAgentBits.countLines(s); }

    private static SubAgentLog.Node node(String type, String judge, String action,
                                         String result, String remark) {
        return SubAgentBits.node(type, judge, action, result, remark);
    }

    static String brief(String s, int max) { return SubAgentBits.brief(s, max); }



    private static String err(String msg) { return SubAgentBits.err(msg); }

    public static JSONArray buildTool(List<SubAgentStore.Sub> subs) {
        return SubAgentCatalog.buildTool(subs);
    }

    public static String promptBlock(List<SubAgentStore.Sub> subs, List<String> toolNames,
                              List<String> providers) {
        return SubAgentCatalog.promptBlock(subs, toolNames, providers);
    }

    public static String joinText(List<String> list) {
        return SubAgentCatalog.joinText(list);
    }

    public static JSONArray buildManageTool(List<String> grantable, List<String> providers) {
        return SubAgentCatalog.buildManageTool(grantable, providers);
    }

    public static String listText(List<SubAgentStore.Sub> subs) {
        return SubAgentCatalog.listText(subs);
    }
}