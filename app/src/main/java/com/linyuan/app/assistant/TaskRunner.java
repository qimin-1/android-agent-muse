package com.linyuan.app.assistant;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.AssistantPanel;
import com.linyuan.app.MainActivity;
import com.linyuan.app.tools.AssistantToolHandler;
import com.linyuan.app.core.ScreenWake;
import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class TaskRunner {

    private static Context ctxRef;

    public static void run(Context ctx, long taskId) throws Exception {
        ctxRef = ctx.getApplicationContext();
        AppDatabase db = new AppDatabase(ctx);
        AppDatabase.ScheduledTask t = db.getScheduledTask(taskId);
        if (t == null || !t.enabled) return;

        if (recentlyRan(ctx, t, taskId)) return;

        android.content.SharedPreferences sp =
                ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        String baseUrl = sp.getString("chatBaseUrl", "");
        String apiKey = sp.getString("chatApiKey", "");
        String model = sp.getString("chatModel", "");
        String sysPrompt = sp.getString("systemPrompt", "");

        if (t.baseUrl != null && !t.baseUrl.trim().isEmpty()) baseUrl = t.baseUrl.trim();
        if (t.apiKey != null && !t.apiKey.trim().isEmpty()) apiKey = t.apiKey.trim();
        if (t.model != null && !t.model.trim().isEmpty()) model = t.model.trim();

        int taskThinkLevel = t.thinkLevel;
        boolean ok = false;
        try {
            // 回报写回助手面板（用户平时说话的那个会话），不是任务创建时记下的会话号
            android.content.SharedPreferences pp =
                    ctx.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE);
            long targetConv = reportConversation(pp, t);
            int maxIter = maxToolIterations(sp);

            String reply = runAssistantTurn(ctx, db, pp, t, taskId, targetConv, maxIter, model);

            if (reply.isEmpty()) {
                handleEmptyReply(ctx, db, taskId);
            }
            ok = true;

            boolean worthNotifying = worthNotifying(t, baseUrl, apiKey, model, reply);

            recordTaskReply(ctx, db, t, reply, targetConv, worthNotifying);

            finishTaskRun(ctx, db, taskId);
        } catch (Exception e) {
            handleRunFailure(ctx, db, taskId, e, ok);
        } finally {
            try { db.close(); } catch (Exception ignored) { }
        }
    }

    /** 组好系统提示与完整工具集，跑一轮任务对话，返回模型回复（可能是空串）。 */
    private static String runAssistantTurn(Context ctx, AppDatabase db, android.content.SharedPreferences pp,
                                           AppDatabase.ScheduledTask t, long taskId, long targetConv,
                                           int maxIter, String model) throws Exception {
        List<AppDatabase.MessageItem> history = loadConversationHistory(db, targetConv);

        // 息屏/锁屏时先点亮、划开滑动锁屏（用户 2026-10-19 需求）：
        // 定时任务通道自己就做，不指望模型想起来调工具。
        String screenNote = screenNoteFor(ctx);

        // 用主助手自己的完整工具集跑这一轮（含派活/屏幕工具），跟面板里说话等价
        SubAgentHost act = acquireAssistantHost(ctx, taskId);
        String m = pickModel(pp, t, model);
        String b = pickBaseUrl(pp, t);
        String k = pickApiKey(pp, t);
        int lv = pickThinkLevel(pp, t);
        String rolePrompt = pp.getString("role_main", "");
        String sys = buildTaskSystemText(act, t, rolePrompt, screenNote);
        JSONArray tools = SubAgentRunner.fullAssistantTools(act, "main");
        return askAssistant(act, t, history, m, b, k, lv, sys, tools, maxIter, taskId, targetConv);
    }

    /** 只有 onlyIfImportant 的任务才再问一次值不值得打扰；其余一律照常提醒。 */
    private static boolean worthNotifying(AppDatabase.ScheduledTask t, String baseUrl, String apiKey,
                                          String model, String reply) {
        if (!t.onlyIfImportant) return true;
        return judgeWorthNotifying(baseUrl, apiKey, model, t.prompt, reply);
    }

    /** 回报写回助手面板：面板里记着的会话优先，没有才退回任务创建时的会话号。 */
    private static long reportConversation(android.content.SharedPreferences pp,
                                          AppDatabase.ScheduledTask t) {
        long panelConv = pp.getLong("convId", 0);
        return panelConv > 0 ? panelConv : t.conversationStart;
    }

    /** 工具轮次上限：没配、或配成非正数时退回 500。 */
    private static int maxToolIterations(android.content.SharedPreferences sp) {
        int maxIter = sp.getInt("maxToolIterations", 500);
        if (maxIter <= 0) maxIter = 500;
        return maxIter;
    }

    /** 这一轮用哪个模型：任务自己的优先，其次助手面板的，最后才是全局默认。 */
    private static String pickModel(android.content.SharedPreferences pp,
                                   AppDatabase.ScheduledTask t, String model) {
        String panelModel = pp.getString("model", "");
        return (t.model != null && !t.model.trim().isEmpty()) ? t.model.trim()
                : (panelModel == null || panelModel.trim().isEmpty() ? model : panelModel.trim());
    }

    /** 这一轮打哪个接口：任务自己的优先，其次助手面板的。 */
    private static String pickBaseUrl(android.content.SharedPreferences pp,
                                      AppDatabase.ScheduledTask t) {
        String panelBase = pp.getString("baseUrl", "");
        return (t.baseUrl != null && !t.baseUrl.trim().isEmpty()) ? t.baseUrl.trim()
                : (panelBase == null ? "" : panelBase.trim());
    }

    /** 这一轮用哪把 key：任务自己的优先，其次助手面板的。 */
    private static String pickApiKey(android.content.SharedPreferences pp,
                                     AppDatabase.ScheduledTask t) {
        String panelKey = pp.getString("apiKey", "");
        return (t.apiKey != null && !t.apiKey.trim().isEmpty()) ? t.apiKey.trim()
                : (panelKey == null ? "" : panelKey.trim());
    }

    /** 这一轮的思考档位：任务上配了就用任务的，否则跟着助手面板走。 */
    private static int pickThinkLevel(android.content.SharedPreferences pp,
                                      AppDatabase.ScheduledTask t) {
        return t.thinkLevel >= 0 ? t.thinkLevel : pp.getInt("thinkLevel", -1);
    }

    /** 这一轮抛了异常：记一次失败，连续三次就停用，否则排下一次；前面已经跑成过就不再上抛。 */
    private static void handleRunFailure(Context ctx, AppDatabase db, long taskId,
                                         Exception e, boolean ok) throws Exception {
        db.markScheduledTaskRun(taskId, false);
        android.util.Log.w("VC_TASK", TaskRunnerText.runFailed(e.getMessage()));
        AppDatabase.ScheduledTask fresh = db.getScheduledTask(taskId);
        if (fresh != null && fresh.failCount >= 3) {
            db.setScheduledTaskEnabled(taskId, false);
        } else if (fresh != null && fresh.scheduleType != 0) {
            TaskScheduler.schedule(ctx, fresh);
        }
        if (!ok) throw e;
    }

    /** 距上次跑不足 6 小时就跳过；顺手把下次闹钟补上。 */
    private static boolean recentlyRan(Context ctx, AppDatabase.ScheduledTask t, long taskId) {
        long since = System.currentTimeMillis() - t.lastRunAt;
        if (t.lastRunAt > 0 && since < 6 * 3600_000L) {
            android.util.Log.i("VC_TASK", TaskRunnerText.recentlyRanSkipped(taskId));

            if (t.scheduleType != 0) {
                try { TaskScheduler.schedule(ctx, t); } catch (Exception ignored) { }
            }
            return true;
        }
        return false;
    }

    /** 息屏/锁屏时先点亮、划开滑动锁屏（用户 2026-10-19 需求）：
     * 定时任务通道自己就做，不指望模型想起来调工具。
     * 返回要追加到系统提示词末尾的处境说明；无事发生返回空串。 */
    private static String screenNoteFor(Context ctx) {
        String screenNote = "";
        try {
            boolean wasOn = ScreenWake.isScreenOn(ctx);
            boolean wasLocked = ScreenWake.isLocked(ctx);
            if (!(wasOn && !wasLocked)) {
                if (ScreenWake.isSecureLock(ctx)) {
                    screenNote = "[Screen] The phone is on a secure lock screen (password/pattern/biometric). "
                            + "Apps cannot unlock it - do not try. If the task needs the screen, say so in your result.";
                } else {
                    boolean woke = ScreenWake.wakeScreen(ctx);
                    boolean unlocked = AssistantAccessibilityService.unlockIfSlidingLock(ctx);
                    StringBuilder sb = new StringBuilder("[Screen] ");
                    if (!wasOn) sb.append(woke ? "Screen was off, turned it on. " : "Tried to turn the screen on. ");
                    if (wasLocked) sb.append(unlocked
                            ? "Lock screen swiped away - the UI is now reachable. "
                            : "Tried to swipe the lock screen away but it did not go (accessibility may be off). ");
                    screenNote = sb.toString().trim();
                }
            }
        } catch (Throwable wakeErr) {
            screenNote = "[Screen] Wake/unlock attempt failed: " + wakeErr.getMessage();
        }
        return screenNote;
    }

    /** 主助手不在就把主助手拉起来；拉不起来如实报失败。 */
    private static SubAgentHost acquireAssistantHost(Context ctx, long taskId) {
        SubAgentHost act = SubAgentHosts.current();
        if (act == null) {
            // 用户定案：不要"残缺版助手"兜底（工具不全，任务根本干不成）。
            // 没界面就把主助手拉起来；拉不起来就如实报失败，等下一轮/下一次重试。
            android.util.Log.i("VC_TASK", TaskRunnerText.assistantMissing(taskId));
            act = SubAgentHosts.wake(ctx);
        }
        if (act == null) {
            throw new IllegalStateException(TaskRunnerText.assistantUnavailable());
        }
        return act;
    }

    /** 拼定时任务这一轮的系统提示词：主助手完整提示词 + 子智能体块 + 处境界定 + 屏幕说明。 */
    private static String buildTaskSystemText(SubAgentHost act, AppDatabase.ScheduledTask t,
                                              String rolePrompt, String screenNote) {
        String sys = act.buildAssistantPrompt(t.prompt, rolePrompt)
                + act.buildAssistantSubAgentBlock("main") + taskFraming();
        if (screenNote != null && !screenNote.isEmpty()) {
            sys = sys + "\n" + screenNote + "\n";
        }
        return sys;
    }

    /** 用主助手自己的完整工具集跑这一轮（含派活/屏幕工具），返回这一轮的正文。 */
    private static String askAssistant(SubAgentHost act, AppDatabase.ScheduledTask t,
                                      List<AppDatabase.MessageItem> history,
                                      String m, String b, String k, int lv, String sys,
                                      JSONArray tools, int maxIter, long taskId, long targetConv)
            throws Exception {
        AiClient.ChatResult r = AiClient.chatWithToolsStream(
                act.buildAssistantSettings(m, b, k, lv), sys, history, t.prompt,
                tools, new AssistantToolHandler(act, "main"), maxIter, null, null, null);
        String reply = r == null || r.content == null ? "" : r.content.trim();
        android.util.Log.i("VC_TASK", TaskRunnerText.fullToolsRun(taskId, tools.length(), targetConv));
        return reply;
    }

    /** 这一轮没有产出：记失败，连续三次就自动停用，否则排下一次。 */
    private static void handleEmptyReply(Context ctx, AppDatabase db, long taskId) {
        android.util.Log.w("VC_TASK", TaskRunnerText.emptyReply(taskId));
        db.markScheduledTaskRun(taskId, false);

        AppDatabase.ScheduledTask freshEmpty = db.getScheduledTask(taskId);
        if (freshEmpty != null && freshEmpty.failCount >= 3) {
            db.setScheduledTaskEnabled(taskId, false);
            android.util.Log.w("VC_TASK", TaskRunnerText.autoDisabled(taskId));
        } else if (freshEmpty != null && freshEmpty.scheduleType != 0) {
            TaskScheduler.schedule(ctx, freshEmpty);
        }
        return;
    }

    /** 把这一轮结果写回助手面板会话，按需发通知。 */
    private static void recordTaskReply(Context ctx, AppDatabase db, AppDatabase.ScheduledTask t,
                                       String reply, long targetConv, boolean worthNotifying) {
        String head = TaskRunnerText.replyHead(t.title);
        db.insertMessage("assistant", head + "\n" + reply
                + "\n\n@@TASK_ID:" + t.id, null, null, 0, targetConv);

        if (t.notify && worthNotifying) {
            notifyDone(ctx, t, reply);
        }
    }

    /** 成功后的收尾：记一次成功、按调度类型决定停用还是排下一次。 */
    private static void finishTaskRun(Context ctx, AppDatabase db, long taskId) {
        db.markScheduledTaskRun(taskId, true);
        AppDatabase.ScheduledTask fresh = db.getScheduledTask(taskId);
        if (fresh != null && fresh.scheduleType == 0) {
            db.setScheduledTaskEnabled(taskId, false);
        } else if (fresh != null && fresh.failCount >= 3) {

            db.setScheduledTaskEnabled(taskId, false);
            android.util.Log.w("VC_TASK", TaskRunnerText.autoDisabled(taskId));
        } else if (fresh != null) {
            TaskScheduler.schedule(ctx, fresh);
        }
    }

    private static List<AppDatabase.MessageItem> loadConversationHistory(AppDatabase db, long conversationId) {
        return db.listRecentMessagesInConversation(conversationId, 60);
    }

    /** 定时任务那一轮的处境说明（接在主助手的完整提示词后面）。 */
    private static String taskFraming() {
        return "\n[This is an automated run of a scheduled task - the user did NOT just speak to you]\n"
                + "The message below is a **task instruction the user set up in advance**, delivered to you automatically at the scheduled time. Execute it as written.\n"
                + "Nobody is watching in real time, and nobody has just approved anything - do not assume the user is online right now.\n"
                + "When done, output the result itself (the user will read it later); no process talk like \"OK, on it\".\n";
    }

    private static boolean judgeWorthNotifying(String base, String key, String model,
                                               String taskPrompt, String result) {
        try {
            String sys = "You are a notification gatekeeper. Based on the user's original request and this run's result, decide whether the user is worth notifying.\n"
                    + "Notify only when the result genuinely satisfies the condition the user asked for; otherwise do not disturb them.\n"
                    + "Output exactly one JSON object: {\"reason\":\"...\",\"notify\":true/false}, and nothing else.";
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", sys));
            msgs.put(new JSONObject().put("role", "user").put("content",
                    "User's original request: " + taskPrompt + "\n\nThis run's result:\n" + result));
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", msgs);
            body.put("stream", false);
            body.put("max_tokens", 110000);
            body.put("temperature", 0.1);
            String resp = AiClient.simpleChat(base, key, body.toString());
            if (resp == null) return true;
            String t = resp.trim();
            int i = t.indexOf('{'), j = t.lastIndexOf('}');
            if (i >= 0 && j > i) {
                JSONObject o = new JSONObject(t.substring(i, j + 1));
                return o.optBoolean("notify", true);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_TASK", TaskRunnerText.judgeFailed(e.getMessage()));
        }
        return true;
    }

    private static void notifyDone(Context ctx, AppDatabase.ScheduledTask t, String reply) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel(
                        "vc_task", TaskRunnerText.channelName(), NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription(TaskRunnerText.channelDescription());
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(ctx, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M)
                flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(ctx, (int) (t.id + 9000), open, flags);

            String title = (t.title == null || t.title.isEmpty()) ? TaskRunnerText.doneFallbackTitle() : t.title;
            String text = reply.length() > 120 ? reply.substring(0, 120) + "…" : reply;
            Notification n = new Notification.Builder(ctx, "vc_task")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("⏰ " + title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(reply))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify((int) (t.id + 9000), n);
        } catch (Exception e) {
            android.util.Log.w("VC_TASK", TaskRunnerText.notifyFailed(e.getMessage()));
        }
    }
}
